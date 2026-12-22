import { useEffect, useMemo, useState } from "react";
import { Activity, GitCommit, GitPullRequest, CircleCheck, Bug, RefreshCw, Code2 } from "lucide-react";
import api from "../services/api";
import "./DeveloperActivity.css";

const EMPTY = { commits: 0, pullRequestsCreated: 0, pullRequestsMerged: 0, issuesOpened: 0, issuesClosedByYou: 0, reviewsSubmitted: 0, linesAdded: 0, linesDeleted: 0, codeFindingsIntroduced: 0, codeFindingsFixed: 0 };
export default function DeveloperActivity() {
  const [data, setData] = useState(null);
  const [repositoryOptions, setRepositoryOptions] = useState([]);
  const [selected, setSelected] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  async function load(repo = selected) {
    setLoading(true); setError("");
    try {
      const response = await api.get("/developer-activity", { params: repo ? { repository: repo } : {} });
      setData(response.data);
      const nextRepositories = (response.data.repositories || []).map(item => item.repository);
      if (!repo) {
        setRepositoryOptions(nextRepositories);
      } else {
        setRepositoryOptions(previous =>
          previous.length ? previous : nextRepositories
        );
      }
    } catch (e) {
      setError(e.response?.data?.message || "Unable to load developer activity. Check your backend and GitHub username in Account.");
    } finally { setLoading(false); }
  }
  useEffect(() => { // eslint-disable-next-line react-hooks/set-state-in-effect
    load("");
  }, []);
  const metrics = data?.metrics || EMPTY;
  const daily = data?.dailyActivity || [];
  const max = Math.max(1, ...daily.map(item => item.count));
  const cards = [
    ["Commits", metrics.commits, GitCommit], ["PRs created", metrics.pullRequestsCreated, GitPullRequest],
    ["PRs merged", metrics.pullRequestsMerged, CircleCheck], ["Issues closed by you", metrics.issuesClosedByYou, Bug],
    ["Lines added", metrics.linesAdded, Code2], ["Code findings fixed", metrics.codeFindingsFixed, CircleCheck],
  ];
  const recent = useMemo(() => data?.recentActivity || [], [data]);
  return <div className="page-content developer-activity-page">
    <div className="welcome-row"><div><p className="eyebrow">PERSONAL CONTRIBUTIONS</p><h2>Developer Activity</h2><p className="muted">Your work across connected GitHub repositories · {data?.period || "Last 365 days"}</p></div>
      <button className="secondary-button" onClick={() => load()} disabled={loading}><RefreshCw size={16} /> Refresh</button></div>
    <div className="developer-filter"><label htmlFor="developer-repo">Repository</label><select id="developer-repo" value={selected} onChange={e => { setSelected(e.target.value); load(e.target.value); }}><option value="">All connected repositories</option>{repositoryOptions.map(repo => <option key={repo} value={repo}>{repo}</option>)}</select></div>
    {error && <div className="error-message">{error}</div>}
    {loading ? <div className="empty-state">Loading your contributions...</div> : data && <>
      <div className="developer-identity"><div className="developer-avatar">{(data.githubUsername || "D").slice(0, 1).toUpperCase()}</div><div><strong>@{data.githubUsername}</strong><span>GitHub contribution summary</span></div></div>
      <div className="developer-metric-grid">{cards.map(([label, value, Icon]) => <article className="developer-metric" key={label}><div className="developer-metric-icon"><Icon size={18} /></div><span>{label}</span><strong>{Number(value || 0).toLocaleString()}</strong></article>)}</div>
      <section className="developer-panel"><div className="developer-panel-heading"><div><h3>Contribution activity</h3><p className="muted">Recorded commits by day over the last year.</p></div><Activity size={20} /></div>
        {daily.length ? <div className="contribution-scroll"><div className="contribution-grid">{daily.map(item => <div key={item.date} className="contribution-cell" title={`${item.date}: ${item.count} commit(s)`} style={{ opacity: 0.2 + (item.count / max) * 0.8 }} />)}</div><div className="contribution-legend"><span>Less</span>{[0.2, 0.4, 0.6, 0.8, 1].map(n => <i key={n} style={{ opacity: n }} />)}<span>More</span></div></div> : <div className="empty-state">No recorded commits for this period yet.</div>}
      </section>
      <section className="developer-panel"><div className="developer-panel-heading"><div><h3>Code contribution summary</h3><p className="muted">Code changes and static-analysis issue movement.</p></div></div><div className="developer-two-column"><div><span>Lines added</span><strong>{metrics.linesAdded}</strong></div><div><span>Lines deleted</span><strong>{metrics.linesDeleted}</strong></div><div><span>Findings introduced</span><strong>{metrics.codeFindingsIntroduced}</strong></div><div><span>Findings fixed</span><strong>{metrics.codeFindingsFixed}</strong></div><div><span>Issues opened</span><strong>{metrics.issuesOpened}</strong></div><div><span>PRs merged</span><strong>{metrics.pullRequestsMerged}</strong></div></div></section>
      <section className="developer-panel"><div className="developer-panel-heading"><div><h3>Repository breakdown</h3><p className="muted">Your recorded work in each connected repository.</p></div></div>{(data.repositories || []).length ? <div className="developer-repo-list">{data.repositories.map(repo => <div className="developer-repo-row" key={repo.repository}><strong>{repo.repository}</strong><span>{repo.commits} commits</span><span>{repo.pullRequests} PRs</span><span>{repo.issues} issues opened</span></div>)}</div> : <div className="empty-state">No connected repositories found.</div>}</section>
      <section className="developer-panel"><div className="developer-panel-heading"><div><h3>Recent commits</h3><p className="muted">Latest activity recorded by CodeInsight.</p></div></div>{recent.length ? <div className="developer-recent-list">{recent.map((row, i) => <div className="developer-recent-row" key={`${row.sha}-${i}`}><GitCommit size={17} /><div><strong>{row.message || "Commit"}</strong><span>{row.repository} · {row.date}</span></div></div>)}</div> : <div className="empty-state">No recent commit activity available.</div>}</section>
      <p className="developer-note">{data.note}</p>
    </>}
  </div>;
}
