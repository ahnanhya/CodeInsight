import { useCallback, useEffect, useMemo, useState } from "react";
import {
  Activity, AlertTriangle, CheckCircle2, RefreshCw, Users,
  TrendingUp, TrendingDown, Minus, GitCommitHorizontal, ChevronDown,
  Lightbulb, Code2, ShieldAlert
} from "lucide-react";
import api from "../services/api";
import "./TeamQuality.css";

const number = value => Number(value || 0).toLocaleString();
const score = value => value === null || value === undefined ? "—" : `${Number(value).toFixed(1)}`;
const dateLabel = value => value ? new Date(value).toLocaleDateString(undefined, { month: "short", day: "numeric" }) : "—";
const shortSha = value => value ? value.slice(0, 7) : "—";

function QualityTrendChart({ history = [] }) {
  const points = history
    .filter(item => item.qualityScore !== null && item.qualityScore !== undefined)
    .slice(-12);
  if (!points.length) {
    return <div className="tq-chart-empty">Quality-score history will appear after completed code reviews have been recorded.</div>;
  }

  const width = 640;
  const height = 190;
  const padX = 24;
  const padY = 20;
  const coords = points.map((item, index) => ({
    x: points.length === 1 ? width / 2 : padX + index * (width - padX * 2) / (points.length - 1),
    y: height - padY - (Math.max(0, Math.min(100, Number(item.qualityScore))) / 100) * (height - padY * 2),
    ...item
  }));
  const path = coords.map((point, index) => `${index ? "L" : "M"} ${point.x} ${point.y}`).join(" ");
  const area = `${path} L ${coords[coords.length - 1].x} ${height - padY} L ${coords[0].x} ${height - padY} Z`;

  return <div className="tq-chart-wrap">
    <svg className="tq-trend-svg" viewBox={`0 0 ${width} ${height}`} role="img" aria-label="Code review quality score trend">
      {[0, 25, 50, 75, 100].map(value => {
        const y = height - padY - (value / 100) * (height - padY * 2);
        return <g key={value}>
          <line x1={padX} x2={width - padX} y1={y} y2={y} className="tq-grid-line" />
          <text x="2" y={y + 4} className="tq-axis-label">{value}</text>
        </g>;
      })}
      <path d={area} className="tq-area" />
      <path d={path} className="tq-line" />
      {coords.map((point, index) => <circle key={`${point.reviewId}-${index}`} cx={point.x} cy={point.y} r="4" className="tq-point">
        <title>{`${dateLabel(point.createdAt)} · ${score(point.qualityScore)}/100`}</title>
      </circle>)}
    </svg>
    <div className="tq-chart-labels"><span>{dateLabel(points[0].createdAt)}</span><span>{dateLabel(points[points.length - 1].createdAt)}</span></div>
  </div>;
}

function buildInsights(data, trend) {
  const insights = [];
  const introduced = Number(data.issuesIntroduced || 0);
  const fixed = Number(data.issuesFixed || 0);
  const remaining = Number(data.latestRemainingIssues || 0);
  const developers = data.developers || [];

  if (!developers.length && !data.totalCommits) {
    return [{ type: "neutral", title: "Waiting for team activity", body: "Connect a GitHub push webhook and record code reviews to build a team quality picture." }];
  }
  if (introduced > fixed) {
    insights.push({ type: "warning", title: "Issue introduction is outpacing fixes", body: `${number(introduced - fixed)} more findings were introduced than fixed in the recorded push activity. Prioritize review of newly changed files.` });
  } else if (fixed > introduced) {
    insights.push({ type: "success", title: "More findings are being fixed", body: `The team has fixed ${number(fixed - introduced)} more findings than it introduced in the recorded push activity.` });
  } else {
    insights.push({ type: "neutral", title: "Issue movement is balanced", body: "Introduced and fixed finding counts are currently equal in the recorded push activity." });
  }
  if (remaining > 0) {
    insights.push({ type: "warning", title: "Outstanding findings remain", body: `The latest recorded branch snapshot reports ${number(remaining)} remaining findings. Review the repository and branch before treating this as a team-wide total.` });
  }
  if (trend?.trendDirection === "DECLINING") {
    insights.push({ type: "warning", title: "Review quality score is declining", body: `The latest completed review score changed by ${score(trend.scoreChange)} points. Check the recent review history for regressions.` });
  } else if (trend?.trendDirection === "IMPROVING") {
    insights.push({ type: "success", title: "Review quality score is improving", body: `The latest completed review score increased by ${score(trend.scoreChange)} points.` });
  }
  if (developers.length) {
    const mostFixes = [...developers].sort((a, b) => Number(b.issuesFixed || 0) - Number(a.issuesFixed || 0))[0];
    if (Number(mostFixes.issuesFixed || 0) > 0) {
      insights.push({ type: "success", title: "Strong issue-resolution contribution", body: `${mostFixes.developer} has the highest recorded fixed-finding count (${number(mostFixes.issuesFixed)}). This is a contribution signal, not an individual code-quality rating.` });
    }
  }
  return insights.slice(0, 4);
}

export default function TeamQuality() {
  const [data, setData] = useState({ totalCommits: 0, issuesIntroduced: 0, issuesFixed: 0, latestRemainingIssues: 0, developers: [], activities: [] });
  const [trendData, setTrendData] = useState({ summary: null, history: [] });
  const [repository, setRepository] = useState("");
  const [repositories, setRepositories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const load = useCallback(async (repo = "") => {
    setLoading(true);
    setError("");
    try {
      const [activityResponse, repositoryResponse, trendResponse] = await Promise.all([
        api.get("/git-activity", { params: repo ? { repository: repo } : {} }),
        api.get("/repositories"),
        api.get("/analytics/quality-trends", { params: repo ? { repositoryName: repo } : {} })
      ]);
      setData(activityResponse.data || {});
      setRepositories(Array.isArray(repositoryResponse.data) ? repositoryResponse.data : []);
      setTrendData(trendResponse.data || { summary: null, history: [] });
    } catch (err) {
      setError(err?.response?.data?.message || "Unable to load team quality. Check the backend and try refreshing.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(""); }, [load]);

  const handleRepository = event => {
    const value = event.target.value;
    setRepository(value);
    load(value);
  };

  const developers = data.developers || [];
  const activities = data.activities || [];
  const summary = trendData.summary || {};
  const history = trendData.history || [];
  const insights = useMemo(() => buildInsights(data, summary), [data, summary]);
  const changedFiles = activity => {
    try { return JSON.parse(activity.changedFilesJson || "[]"); } catch { return []; }
  };
  const analysisStatus = status => ({
    BASELINE: "Baseline",
    COMPLETED: "Analyzed",
    FAILED: "Analysis failed",
    PENDING: "Analysis pending"
  }[String(status || "PENDING").toUpperCase()] || "Status unavailable");

  const sortedDevelopers = [...developers].sort((a, b) =>
    Number(b.issuesFixed || 0) - Number(a.issuesFixed || 0)
    || Number(a.issuesIntroduced || 0) - Number(b.issuesIntroduced || 0)
  );
  const trendIcon = summary.trendDirection === "IMPROVING"
    ? <TrendingUp size={17} />
    : summary.trendDirection === "DECLINING"
      ? <TrendingDown size={17} />
      : <Minus size={17} />;

  return <div className="page-content team-quality-page">
    <div className="welcome-row team-quality-heading">
      <div>
        <p className="eyebrow">DEVELOPMENT INTELLIGENCE</p>
        <h2>Team Quality</h2>
        <p className="muted">A quality-first view of team contributions, review outcomes and improvement signals.</p>
      </div>
      <div className="team-quality-actions">
        <select aria-label="Filter repository" value={repository} onChange={handleRepository}>
          <option value="">All connected repositories</option>
          {repositories.map(repo => <option key={repo.id} value={repo.fullName}>{repo.fullName}</option>)}
        </select>
        <button className="secondary-button" onClick={() => load(repository)} disabled={loading}>
          <RefreshCw size={16} /> Refresh
        </button>
      </div>
    </div>

    {error && <div className="error-message">{error}</div>}

    <div className="stats-grid team-quality-stats">
      <article className="stat-card">
        <div className="stat-card-top"><span>Latest review quality</span><Activity size={20} /></div>
        <strong>{loading ? "…" : summary.latestScore == null ? "—" : `${score(summary.latestScore)}/100`}</strong>
        <small>{summary.totalAnalyses ? `${number(summary.totalAnalyses)} completed reviews` : "No completed review scores yet"}</small>
      </article>
      <article className="stat-card">
        <div className="stat-card-top"><span>Issues fixed</span><CheckCircle2 size={20} /></div>
        <strong>{loading ? "…" : number(data.issuesFixed)}</strong>
        <small>Tracked findings no longer present</small>
      </article>
      <article className="stat-card">
        <div className="stat-card-top"><span>Issues introduced</span><AlertTriangle size={20} /></div>
        <strong>{loading ? "…" : number(data.issuesIntroduced)}</strong>
        <small>New findings in tracked push activity</small>
      </article>
      <article className="stat-card">
        <div className="stat-card-top"><span>Active contributors</span><Users size={20} /></div>
        <strong>{loading ? "…" : number(developers.length)}</strong>
        <small>Authors in the recorded activity window</small>
      </article>
    </div>

    <section className="team-quality-section tq-overview-grid">
      <article className="tq-panel tq-trend-panel">
        <div className="tq-panel-heading">
          <div><h2>Team quality trend</h2><p className="muted">Quality scores from completed pull-request reviews.</p></div>
          <span className={`tq-trend-state ${String(summary.trendDirection || "INSUFFICIENT_DATA").toLowerCase()}`}>
            {trendIcon}{summary.trendDirection === "INSUFFICIENT_DATA" || !summary.trendDirection ? "Not enough data" : summary.trendDirection.toLowerCase()}
          </span>
        </div>
        <QualityTrendChart history={history} />
        <div className="tq-trend-summary">
          <div><span>Average score</span><strong>{summary.averageScore == null ? "—" : score(summary.averageScore)}</strong></div>
          <div><span>Highest score</span><strong>{summary.highestScore == null ? "—" : score(summary.highestScore)}</strong></div>
          <div><span>Lowest score</span><strong>{summary.lowestScore == null ? "—" : score(summary.lowestScore)}</strong></div>
        </div>
      </article>
      <article className="tq-panel tq-insights-panel">
        <div className="tq-panel-heading">
          <div><h2>Team improvement insights</h2><p className="muted">Evidence-based signals from recorded activity.</p></div>
          <Lightbulb size={20} />
        </div>
        <div className="tq-insights-list">
          {insights.map((insight, index) => <div className={`tq-insight ${insight.type}`} key={`${insight.title}-${index}`}>
            <span className="tq-insight-icon">{insight.type === "warning" ? <ShieldAlert size={17} /> : insight.type === "success" ? <CheckCircle2 size={17} /> : <Activity size={17} />}</span>
            <div><strong>{insight.title}</strong><p>{insight.body}</p></div>
          </div>)}
        </div>
        <p className="tq-insight-note">These are rule-based observations from stored metrics, not AI-generated judgments about individual developers.</p>
      </article>
    </section>

    <section className="team-quality-section">
      <div className="section-heading">
        <div><h2>Developer contribution analytics</h2><p className="muted">Compare issue movement and code contribution without treating commit volume as code quality.</p></div>
        <Code2 size={20} />
      </div>
      <div className="table-card">
        <div className="table-scroll">
          <table>
            <thead><tr><th>Developer</th><th>Push actor</th><th>Commits</th><th>Findings introduced</th><th>Findings fixed</th><th>Net issue movement</th><th>Lines changed</th></tr></thead>
            <tbody>
              {sortedDevelopers.length ? sortedDevelopers.map(person => {
                const net = Number(person.issuesFixed || 0) - Number(person.issuesIntroduced || 0);
                return <tr key={`${person.developer}-${person.email || ""}`}>
                  <td className="repo-name">{person.developer}{person.email ? <small className="team-quality-email">{person.email}</small> : null}</td>
                  <td>{(person.pushActors || []).join(", ") || "—"}</td>
                  <td>{number(person.commits)}</td>
                  <td><span className="quality-pill warning">{number(person.issuesIntroduced)}</span></td>
                  <td><span className="quality-pill success">{number(person.issuesFixed)}</span></td>
                  <td><span className={`quality-pill ${net > 0 ? "success" : net < 0 ? "warning" : "neutral"}`}>{net > 0 ? "+" : ""}{number(net)}</span></td>
                  <td>{number(Number(person.linesAdded || 0) + Number(person.linesDeleted || 0))}</td>
                </tr>;
              }) : <tr><td colSpan="7" className="team-quality-empty">{loading ? "Loading developer contributions…" : "No push activity recorded yet. Connect a GitHub push webhook to begin monitoring."}</td></tr>}
            </tbody>
          </table>
        </div>
      </div>
      <p className="tq-table-note">Net issue movement = findings fixed minus findings introduced. It is a contribution indicator, not a developer quality score.</p>
    </section>

    <section className="team-quality-section">
      <div className="section-heading"><div><h2>Outstanding quality snapshot</h2><p className="muted">Latest branch snapshot reported by the push-analysis pipeline.</p></div><AlertTriangle size={20} /></div>
      <div className="tq-snapshot-grid">
        <div className="tq-snapshot-card"><span>Latest remaining findings</span><strong>{loading ? "…" : number(data.latestRemainingIssues)}</strong><small>Latest recorded commit snapshot in the selected scope</small></div>
        <div className="tq-snapshot-card"><span>Recorded push commits</span><strong>{loading ? "…" : number(data.totalCommits)}</strong><small>Used as supporting activity context, not a quality score</small></div>
        <div className="tq-snapshot-card"><span>Completed review analyses</span><strong>{loading ? "…" : number(summary.totalAnalyses)}</strong><small>Source for the quality-score trend above</small></div>
      </div>
    </section>

    <details className="team-quality-section tq-history-details">
      <summary><span><GitCommitHorizontal size={19} /> Recent commit activity</span><ChevronDown size={18} /></summary>
      <p className="muted tq-history-description">Commit-level detail is retained here for traceability instead of taking over the Team Quality page.</p>
      <div className="commit-activity-list">
        {activities.length ? activities.map(activity => <article className="commit-activity-card" key={activity.id || activity.commitSha}>
          <div className="commit-activity-top">
            <div className="commit-activity-title">
              <span className="commit-avatar"><Code2 size={18} /></span>
              <div><strong>{activity.commitMessage?.split("\n")[0] || "Commit without a message"}</strong><p>{activity.authorName || activity.actorLogin || "Unknown author"} · pushed by {activity.actorLogin || "unknown"} · {activity.repositoryName} · {activity.branchName}</p></div>
            </div>
            <span className={`status ${String(activity.analysisStatus || "pending").toLowerCase()}`}>{analysisStatus(activity.analysisStatus)}</span>
          </div>
          {activity.analysisStatus === "FAILED" && <p className="commit-analysis-error"><strong>Analysis failed:</strong> {activity.analysisError || "No error detail was saved for this run."}</p>}
          <div className="commit-activity-meta"><span title={activity.commitSha}>Commit {shortSha(activity.commitSha)}</span><span>Committed {activity.committedAt ? new Date(activity.committedAt).toLocaleString() : "—"}</span><span>Push received {activity.pushedAt ? new Date(activity.pushedAt).toLocaleString() : "—"}</span><span>+{number(activity.addedLines)} / −{number(activity.deletedLines)} lines</span></div>
          <div className="commit-impact"><span className="quality-pill warning">+{number(activity.introducedIssues)} introduced</span><span className="quality-pill success">−{number(activity.fixedIssues)} fixed</span><span className="quality-pill neutral">{number(activity.remainingIssues)} remaining</span></div>
          <div className="commit-files">{changedFiles(activity).length ? changedFiles(activity).map(file => <span key={file}>{file}</span>) : <span>No changed-file details supplied by GitHub.</span>}</div>
        </article>) : <div className="team-quality-empty">{loading ? "Loading commit history…" : "No commit activity available yet."}</div>}
      </div>
    </details>

    <p className="team-quality-footnote">{data.analysisNote || "CodeInsight analyses changed Java files from GitHub push events."} Review quality scores come from completed pull-request analyses. Push snapshots and PR review scores are separate data sources.</p>
  </div>;
}
