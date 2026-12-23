import { useCallback, useEffect, useState } from "react";
import { Activity, AlertTriangle, CheckCircle2, GitCommitHorizontal, RefreshCw, Users, FileCode2, TrendingUp } from "lucide-react";
import api from "../services/api";
import "./TeamQuality.css";

const number = value => Number(value || 0).toLocaleString();
const date = value => value ? new Date(value).toLocaleString() : "—";
const shortSha = value => value ? value.slice(0, 7) : "—";

export default function TeamQuality() {
  const [data, setData] = useState({ totalCommits: 0, issuesIntroduced: 0, issuesFixed: 0, latestRemainingIssues: 0, developers: [], activities: [] });
  const [repository, setRepository] = useState("");
  const [repositories, setRepositories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const load = useCallback(async (repo = "") => {
    setLoading(true); setError("");
    try {
      const [activityResponse, repositoryResponse] = await Promise.all([
        api.get("/git-activity", { params: repo ? { repository: repo } : {} }),
        api.get("/repositories")
      ]);
      setData(activityResponse.data || {});
      setRepositories(Array.isArray(repositoryResponse.data) ? repositoryResponse.data : []);
    } catch (err) {
      setError(err?.response?.data?.message || "Unable to load team quality activity. Check the backend and GitHub webhook setup.");
    } finally { setLoading(false); }
  }, []);

  useEffect(() => { load(""); }, [load]);

  const handleRepository = event => { const value = event.target.value; setRepository(value); load(value); };
  const developers = data.developers || [];
  const activities = data.activities || [];
  const changedFiles = activity => {
    try { return JSON.parse(activity.changedFilesJson || "[]"); } catch { return []; }
  };
  const analysisStatus = status => ({
    BASELINE: "Baseline",
    COMPLETED: "Analyzed",
    FAILED: "Analysis failed",
    PENDING: "Analysis pending",
  }[String(status || "PENDING").toUpperCase()] || "Status unavailable");

  return <div className="page-content team-quality-page">
    <div className="welcome-row team-quality-heading">
      <div><p className="eyebrow">DEVELOPMENT INTELLIGENCE</p><h2>Team Quality</h2><p className="muted">Understand how every push affects the health of your Java project.</p></div>
      <div className="team-quality-actions">
        <select aria-label="Filter repository" value={repository} onChange={handleRepository}>
          <option value="" disabled hidden>Repositories</option>
          {repositories.map(repo => <option key={repo.id} value={repo.fullName}>{repo.fullName}</option>)}
        </select>
        <button className="secondary-button" onClick={() => load(repository)} disabled={loading}><RefreshCw size={16}/> Refresh</button>
      </div>
    </div>
    {error && <div className="error-message">{error}</div>}
    <div className="stats-grid team-quality-stats">
      <article className="stat-card"><div className="stat-card-top"><span>Recorded commits</span><GitCommitHorizontal size={20}/></div><strong>{loading ? "…" : number(data.totalCommits)}</strong><small>Push activity captured</small></article>
      <article className="stat-card"><div className="stat-card-top"><span>Issues introduced</span><AlertTriangle size={20}/></div><strong>{loading ? "…" : number(data.issuesIntroduced)}</strong><small>New findings in changed Java files</small></article>
      <article className="stat-card"><div className="stat-card-top"><span>Issues fixed</span><CheckCircle2 size={20}/></div><strong>{loading ? "…" : number(data.issuesFixed)}</strong><small>Previously tracked findings no longer present</small></article>
      <article className="stat-card"><div className="stat-card-top"><span>Latest remaining issues</span><Activity size={20}/></div><strong>{loading ? "…" : number(data.latestRemainingIssues)}</strong><small>In latest successfully analysed snapshot</small></article>
    </div>
    <section className="team-quality-section">
      <div className="section-heading"><div><h2>Developer contribution quality</h2><p className="muted">Contributions are measured by code-quality outcomes, not commit volume alone.</p></div><Users size={20}/></div>
      <div className="table-card"><div className="table-scroll"><table><thead><tr><th>Commit author</th><th>GitHub push actor(s)</th><th>Commits</th><th>Issues introduced</th><th>Issues fixed</th><th>Lines added</th><th>Lines deleted</th></tr></thead><tbody>
        {developers.length ? developers.map(person => <tr key={person.developer}><td className="repo-name">{person.developer}{person.email ? <small className="team-quality-email">{person.email}</small> : null}</td><td>{(person.pushActors || []).join(", ") || "—"}</td><td>{number(person.commits)}</td><td><span className="quality-pill warning">{number(person.issuesIntroduced)}</span></td><td><span className="quality-pill success">{number(person.issuesFixed)}</span></td><td>{number(person.linesAdded)}</td><td>{number(person.linesDeleted)}</td></tr>) : <tr><td colSpan="7" className="team-quality-empty">{loading ? "Loading developer activity…" : "No push activity recorded yet. Connect a GitHub push webhook to begin monitoring."}</td></tr>}
      </tbody></table></div></div>
    </section>
    <section className="team-quality-section">
      <div className="section-heading"><div><h2>Commit quality history</h2><p className="muted">Each push is linked to its developer, changed files and quality impact.</p></div><TrendingUp size={20}/></div>
      <div className="commit-activity-list">
        {activities.length ? activities.map(activity => <article className="commit-activity-card" key={activity.id || activity.commitSha}>
          <div className="commit-activity-top"><div className="commit-activity-title"><span className="commit-avatar"><FileCode2 size={18}/></span><div><strong>{activity.commitMessage?.split("\n")[0] || "Commit without a message"}</strong><p>{activity.authorName || activity.actorLogin || "Unknown author"} · pushed by {activity.actorLogin || "unknown"} · {activity.repositoryName} · {activity.branchName}</p></div></div><span className={`status ${String(activity.analysisStatus || "pending").toLowerCase()}`} title={activity.analysisStatus === "FAILED" ? "The commit was recorded; its code analysis did not complete." : undefined}>{analysisStatus(activity.analysisStatus)}</span></div>
          {activity.analysisStatus === "FAILED" && <p className="commit-analysis-error"><strong>Analysis failed:</strong> {activity.analysisError || "The commit was recorded, but CodeInsight could not analyze one or more changed Java files. No error detail was saved for this earlier run."}</p>}
          <div className="commit-activity-meta"><span title={activity.commitSha}>Commit {shortSha(activity.commitSha)}</span><span>Committed {date(activity.committedAt)}</span><span>Push received {date(activity.pushedAt)}</span><span>+{number(activity.addedLines)} / −{number(activity.deletedLines)} lines</span></div>
          <div className="commit-impact"><span className="quality-pill warning">+{number(activity.introducedIssues)} introduced</span><span className="quality-pill success">−{number(activity.fixedIssues)} fixed</span><span className="quality-pill neutral">{number(activity.remainingIssues)} remaining</span></div>
          <div className="commit-files">{changedFiles(activity).length ? changedFiles(activity).map(file => <span key={file}>{file}</span>) : <span>No changed-file details supplied by GitHub.</span>}</div>
        </article>) : <div className="team-quality-empty">{loading ? "Loading commit history…" : "No commit activity available yet."}</div>}
      </div>
    </section>
    <p className="team-quality-footnote">{data.analysisNote || "CodeInsight analyses changed Java files from GitHub push events."} Push actor and commit author are shown separately when GitHub provides both. A local commit is visible only after it is pushed to GitHub.</p>
  </div>;
}
