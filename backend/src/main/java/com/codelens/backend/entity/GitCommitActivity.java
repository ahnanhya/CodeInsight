package com.codelens.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "git_commit_activities", uniqueConstraints = @UniqueConstraint(name = "uk_git_activity_sha", columnNames = "commit_sha"), indexes = {@Index(name = "idx_git_activity_repo_branch_time", columnList = "repository_name, branch_name, pushed_at"), @Index(name = "idx_git_activity_actor", columnList = "actor_login")})
public class GitCommitActivity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name="repository_name", nullable=false, length=205) private String repositoryName;
    @Column(name="branch_name", nullable=false, length=200) private String branchName;
    @Column(name="commit_sha", nullable=false, unique=true, length=40) private String commitSha;
    @Column(name="commit_message", columnDefinition="TEXT") private String commitMessage;
    @Column(name="author_name", length=200) private String authorName;
    @Column(name="author_email", length=255) private String authorEmail;
    @Column(name="actor_login", length=100) private String actorLogin;
    @Column(name="committed_at") private LocalDateTime committedAt;
    @Column(name="pushed_at", nullable=false) private LocalDateTime pushedAt;
    @Column(name="changed_files_json", columnDefinition="LONGTEXT") private String changedFilesJson;
    @Column(name="finding_fingerprints", columnDefinition="LONGTEXT") private String findingFingerprints;
    @Column(name="analysis_error", columnDefinition="TEXT") private String analysisError;
    private Integer addedLines=0;
    private Integer deletedLines=0;
    private Integer introducedIssues=0;
    private Integer fixedIssues=0;
    private Integer remainingIssues=0;
    private String analysisStatus="PENDING";
    public Long getId(){return id;} public String getRepositoryName(){return repositoryName;} public void setRepositoryName(String v){repositoryName=v;}
    public String getBranchName(){return branchName;} public void setBranchName(String v){branchName=v;} public String getCommitSha(){return commitSha;} public void setCommitSha(String v){commitSha=v;}
    public String getCommitMessage(){return commitMessage;} public void setCommitMessage(String v){commitMessage=v;} public String getAuthorName(){return authorName;} public void setAuthorName(String v){authorName=v;}
    public String getAuthorEmail(){return authorEmail;} public void setAuthorEmail(String v){authorEmail=v;} public String getActorLogin(){return actorLogin;} public void setActorLogin(String v){actorLogin=v;}
    public LocalDateTime getCommittedAt(){return committedAt;} public void setCommittedAt(LocalDateTime v){committedAt=v;} public LocalDateTime getPushedAt(){return pushedAt;} public void setPushedAt(LocalDateTime v){pushedAt=v;}
    public String getChangedFilesJson(){return changedFilesJson;} public void setChangedFilesJson(String v){changedFilesJson=v;} public String getFindingFingerprints(){return findingFingerprints;} public void setFindingFingerprints(String v){findingFingerprints=v;}
    public Integer getAddedLines(){return addedLines;} public void setAddedLines(Integer v){addedLines=v;} public Integer getDeletedLines(){return deletedLines;} public void setDeletedLines(Integer v){deletedLines=v;}
    public Integer getIntroducedIssues(){return introducedIssues;} public void setIntroducedIssues(Integer v){introducedIssues=v;} public Integer getFixedIssues(){return fixedIssues;} public void setFixedIssues(Integer v){fixedIssues=v;}
    public Integer getRemainingIssues(){return remainingIssues;} public void setRemainingIssues(Integer v){remainingIssues=v;} public String getAnalysisStatus(){return analysisStatus;} public void setAnalysisStatus(String v){analysisStatus=v;}
    public String getAnalysisError(){return analysisError;} public void setAnalysisError(String v){analysisError=v;}
}
