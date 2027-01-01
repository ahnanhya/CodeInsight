import { useEffect, useState } from "react";
import { AlertTriangle, RefreshCw, ShieldCheck, GitCompareArrows } from "lucide-react";
import { getCrossRepositoryRisk } from "../services/api";
import "./CrossRepository.css";

const riskClass = (score) => score >= 75 ? "critical" : score >= 50 ? "high" : score >= 25 ? "moderate" : "low";
const errorText = (error) => error.response?.data?.message || error.message || "Unable to load cross-repository analysis.";

export default function CrossRepository() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  async function load() {
    setLoading(true); setError("");
    try { const response = await getCrossRepositoryRisk(); setData(response.data); }
    catch (err) { setError(errorText(err)); }
    finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);
  const items = data?.repositories || [];
  return <main className="page-content cross-repo-page">
    <header className="welcome-row"><div><p className="eyebrow">PORTFOLIO INTELLIGENCE</p><h2>Cross-Repository Analysis</h2><p className="muted">Compare security exposure and risk across all connected repositories.</p></div><button className="secondary-button" onClick={load} disabled={loading}><RefreshCw size={16}/> Refresh</button></header>
    {error && <p className="cross-error">{error}</p>}
    <section className="cross-summary-grid">
      <article><span>Connected repositories</span><strong>{loading ? "—" : data?.repositoryCount ?? 0}</strong><small>Repositories in this account</small></article>
      <article><span>Average risk score</span><strong>{loading ? "—" : data?.averageRiskScore ?? 0}<small> / 100</small></strong><small>Average latest risk score</small></article>
      <article><span>Critical repositories</span><strong>{loading ? "—" : data?.criticalRepositories ?? 0}</strong><small>Risk score of 75 or higher</small></article>
    </section>
    <section className="cross-list-section"><div className="cross-section-title"><div><h3>Repository risk comparison</h3><p>Sorted from highest to lowest risk. Repositories without a completed analysis are shown as unscanned.</p></div><GitCompareArrows size={21}/></div>
      {loading ? <p className="cross-empty">Calculating repository risk…</p> : !items.length ? <p className="cross-empty">Connect repositories to compare their risk.</p> : <div className="cross-repo-list">{items.map((repo) => <article key={repo.repositoryId} className="cross-repo-row"><div className="cross-repo-main"><div className={`cross-repo-icon ${riskClass(repo.riskScore)}`}><ShieldCheck size={19}/></div><div><strong>{repo.repositoryName}</strong><span>{repo.scannedAt ? `Scanned ${new Date(repo.scannedAt).toLocaleString()}` : "No completed analysis yet"}</span></div></div><div className="cross-repo-findings"><span><b>{repo.criticalCount || 0}</b> critical</span><span><b>{repo.highCount || 0}</b> high</span><span><b>{repo.securityFindingCount || 0}</b> security findings</span></div><div className="cross-repo-score"><strong>{repo.riskScore}</strong><span>/100</span><em className={riskClass(repo.riskScore)}>{repo.riskLevel || "UNSCANNED"}</em></div><div className="cross-risk-track"><span className={riskClass(repo.riskScore)} style={{ width: `${repo.riskScore}%` }}/></div></article>)}</div>}
    </section>
    <p className="cross-note"><AlertTriangle size={15}/> Risk scores are based on detected source-pattern findings and analysis coverage. This is not dependency CVE scanning or a full penetration test.</p>
  </main>;
}
