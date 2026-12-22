package com.codelens.backend.service;

import com.codelens.backend.entity.*;
import com.codelens.backend.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;

@Service
public class DeveloperActivityService {
    private final UserRepository users;
    private final ConnectedRepositoryRepository repositories;
    private final GitCommitActivityRepository commits;
    private final GitHubService github;

    public DeveloperActivityService(UserRepository users, ConnectedRepositoryRepository repositories,
            GitCommitActivityRepository commits, GitHubService github) {
        this.users = users; this.repositories = repositories; this.commits = commits; this.github = github;
    }

    public Map<String,Object> getActivity(String email, String repositoryFilter) {
        User user = users.findByEmailIgnoreCase(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
        String login = user.getGithubUsername() == null ? "" : user.getGithubUsername().trim();
        if (login.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Add your GitHub username in Account before opening Developer Activity.");

        List<ConnectedRepository> connected = repositories.findAllByUser_IdOrderByConnectedAtDesc(user.getId());
        if (repositoryFilter != null && !repositoryFilter.isBlank()) {
            connected = connected.stream().filter(r -> r.getFullName().equalsIgnoreCase(repositoryFilter)).toList();
        }
        Map<String,Integer> daily = new TreeMap<>();
        List<Map<String,Object>> activityRows = new ArrayList<>();
        int commitCount=0, added=0, deleted=0, introduced=0, fixed=0;
        int prsCreated=0, prsMerged=0, issuesOpened=0, issuesClosed=0, reviews=0;
        List<Map<String,Object>> repoStats = new ArrayList<>();
        LocalDate since = LocalDate.now().minusDays(364);

        for (ConnectedRepository repo : connected) {
            int repoCommits=0, repoPrs=0, repoIssues=0;
            for (GitCommitActivity c : commits.findByRepositoryNameIgnoreCaseOrderByPushedAtDescIdDesc(repo.getFullName())) {
                boolean mine = login.equalsIgnoreCase(nvl(c.getActorLogin())) ||
                        (c.getAuthorEmail()!=null && c.getAuthorEmail().equalsIgnoreCase(user.getEmail()));
                if (!mine) continue;
                LocalDate date = c.getCommittedAt()!=null ? c.getCommittedAt().toLocalDate() : c.getPushedAt().toLocalDate();
                if (date.isBefore(since)) continue;
                commitCount++; repoCommits++; added+=nz(c.getAddedLines()); deleted+=nz(c.getDeletedLines());
                introduced+=nz(c.getIntroducedIssues()); fixed+=nz(c.getFixedIssues());
                daily.merge(date.toString(),1,Integer::sum);
                Map<String,Object> row = new LinkedHashMap<>();
                row.put("type","COMMIT"); row.put("repository",repo.getFullName());
                row.put("message",c.getCommitMessage()); row.put("date",date.toString()); row.put("sha",c.getCommitSha());
                activityRows.add(row);
            }
            String owner=repo.getOwner(), name=repo.getRepoName();
            List<Map<String,Object>> pulls=github.getDeveloperPullRequests(owner,name);
            for (Map<String,Object> pr : pulls) {
                Map<String,Object> author=map(pr.get("user"));
                if (!login.equalsIgnoreCase(str(author.get("login")))) continue;
                if (recent(str(pr.get("created_at")), since)) prsCreated++;
                if (Boolean.TRUE.equals(pr.get("merged")) || pr.get("merged_at")!=null) prsMerged++;
                repoPrs++;
            }
            List<Map<String,Object>> issues=github.getDeveloperIssues(owner,name);
            for (Map<String,Object> issue : issues) {
                if (issue.containsKey("pull_request")) continue;
                Map<String,Object> author=map(issue.get("user"));
                if (login.equalsIgnoreCase(str(author.get("login"))) && recent(str(issue.get("created_at")),since)) issuesOpened++;
                Map<String,Object> closer=map(issue.get("closed_by"));
                if ("closed".equalsIgnoreCase(str(issue.get("state"))) && login.equalsIgnoreCase(str(closer.get("login")))) issuesClosed++;
                if (login.equalsIgnoreCase(str(author.get("login")))) repoIssues++;
            }
            repoStats.add(Map.of("repository",repo.getFullName(),"commits",repoCommits,"pullRequests",repoPrs,"issues",repoIssues));
        }
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("githubUsername",login); out.put("repositories",repoStats);
        out.put("metrics",Map.of("commits",commitCount,"pullRequestsCreated",prsCreated,"pullRequestsMerged",prsMerged,
                "issuesOpened",issuesOpened,"issuesClosedByYou",issuesClosed,"reviewsSubmitted",reviews,
                "linesAdded",added,"linesDeleted",deleted,"codeFindingsIntroduced",introduced,"codeFindingsFixed",fixed));
        out.put("dailyActivity",daily.entrySet().stream().map(e -> Map.of("date",e.getKey(),"count",e.getValue())).toList());
        out.put("recentActivity",activityRows.stream().limit(50).toList());
        out.put("period","Last 365 days");
        out.put("note","Commit and code-finding metrics use activity already recorded by CodeInsight. PR and issue metrics are read from GitHub. Review count is reserved until review pagination is enabled.");
        return out;
    }
    private boolean recent(String value, LocalDate since) { try { return !OffsetDateTime.parse(value).toLocalDate().isBefore(since); } catch(Exception e){return false;} }
    @SuppressWarnings("unchecked") private Map<String,Object> map(Object o){return o instanceof Map<?,?> m?(Map<String,Object>)m:Collections.emptyMap();}
    private String str(Object o){return o==null?"":String.valueOf(o);} private String nvl(String s){return s==null?"":s;} private int nz(Integer n){return n==null?0:n;}
}
