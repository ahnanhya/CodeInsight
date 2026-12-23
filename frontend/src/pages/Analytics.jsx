import { useCallback, useEffect, useMemo, useState } from "react";
import {
  BarChart3,
  Bug,
  ChartNoAxesCombined,
  RefreshCw,
  ShieldAlert,
} from "lucide-react";

import {
  getIssueTypeAnalytics,
  getSeverityAnalytics,
} from "../services/api";

function Analytics() {
  const [issueTypes, setIssueTypes] = useState({});
  const [severity, setSeverity] = useState({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const loadAnalytics = useCallback(async () => {
    setLoading(true);
    setError("");

    try {
      const [issueResponse, severityResponse] = await Promise.all([
        getIssueTypeAnalytics(),
        getSeverityAnalytics(),
      ]);

      setIssueTypes(issueResponse.data || {});
      setSeverity(severityResponse.data || {});
    } catch (err) {
      setError("Unable to load analytics. Check your backend connection and API paths.");
      console.error(err);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    loadAnalytics();
  }, [loadAnalytics]);

  const issueEntries = useMemo(
    () =>
      Object.entries(issueTypes)
        .map(([name, value]) => [name, Number(value) || 0])
        .filter(([, value]) => value >= 0)
        .sort((a, b) => b[1] - a[1]),
    [issueTypes]
  );

  const severityEntries = useMemo(
    () => [
      { name: "HIGH", value: Number(severity.HIGH) || 0 },
      { name: "MEDIUM", value: Number(severity.MEDIUM) || 0 },
      { name: "LOW", value: Number(severity.LOW) || 0 },
    ],
    [severity]
  );

  const totalFindings = issueEntries.reduce((total, [, value]) => total + value, 0);
  const totalSeverityFindings = severityEntries.reduce(
    (total, item) => total + item.value,
    0
  );
  const maxIssue = Math.max(1, ...issueEntries.map(([, value]) => value));
  const maxSeverity = Math.max(1, ...severityEntries.map(item => item.value));
  const mostCommonIssue = issueEntries[0];

  return (
    <div className="page-content">
      <div className="welcome-row">
        <div>
          <p className="eyebrow">TECHNICAL QUALITY BREAKDOWN</p>
          <h2>Analytics</h2>
          <p className="muted">
            Explore detected issue patterns and severity distribution across analyzed code.
          </p>
        </div>

        <button
          className="secondary-button"
          type="button"
          onClick={loadAnalytics}
          disabled={loading}
        >
          <RefreshCw size={16} /> Refresh
        </button>
      </div>

      {error && <div className="error-message">{error}</div>}

      {loading ? (
        <div className="empty-state">Loading technical analytics...</div>
      ) : (
        <>
          <div className="stats-grid">
            <article className="stat-card">
              <div className="stat-card-top">
                <span>Findings by type</span>
                <Bug size={20} />
              </div>
              <strong>{totalFindings.toLocaleString()}</strong>
              <small>Sum of the returned issue-type counts</small>
            </article>

            <article className="stat-card">
              <div className="stat-card-top">
                <span>Most common issue</span>
                <ChartNoAxesCombined size={20} />
              </div>
              <strong className="analytics-highlight-value">
                {mostCommonIssue ? mostCommonIssue[0].replaceAll("_", " ") : "—"}
              </strong>
              <small>
                {mostCommonIssue
                  ? `${mostCommonIssue[1].toLocaleString()} recorded findings`
                  : "No issue-type data available"}
              </small>
            </article>

            <article className="stat-card">
              <div className="stat-card-top">
                <span>High severity</span>
                <ShieldAlert size={20} />
              </div>
              <strong>{Number(severity.HIGH || 0).toLocaleString()}</strong>
              <small>High-severity findings in the severity summary</small>
            </article>

            <article className="stat-card">
              <div className="stat-card-top">
                <span>Severity total</span>
                <BarChart3 size={20} />
              </div>
              <strong>{totalSeverityFindings.toLocaleString()}</strong>
              <small>High, medium and low severity counts</small>
            </article>
          </div>

          <div className="analytics-grid">
            <section className="chart-card">
              <div className="chart-heading">
                <div>
                  <h3>Issues by Type</h3>
                  <p className="muted">
                    Which categories of issues are appearing most often.
                  </p>
                </div>
                <ChartNoAxesCombined size={21} />
              </div>

              {issueEntries.length === 0 ? (
                <div className="empty-state">No issue-type data available.</div>
              ) : (
                <div className="bar-chart">
                  {issueEntries.map(([name, value]) => (
                    <div className="bar-item" key={name}>
                      <div className="bar-label">
                        <span>{name.replaceAll("_", " ")}</span>
                        <strong>{value.toLocaleString()}</strong>
                      </div>
                      <div className="bar-track">
                        <div
                          className="bar-fill purple-fill"
                          style={{ width: `${(value / maxIssue) * 100}%` }}
                        />
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </section>

            <section className="chart-card">
              <div className="chart-heading">
                <div>
                  <h3>Severity Distribution</h3>
                  <p className="muted">
                    Findings grouped by their recorded severity.
                  </p>
                </div>
                <BarChart3 size={21} />
              </div>

              <div className="severity-chart">
                {severityEntries.map(item => (
                  <div className="bar-item" key={item.name}>
                    <div className="bar-label">
                      <span>{item.name}</span>
                      <strong>{item.value.toLocaleString()}</strong>
                    </div>
                    <div className="bar-track">
                      <div
                        className={`bar-fill ${item.name.toLowerCase()}-fill`}
                        style={{ width: `${(item.value / maxSeverity) * 100}%` }}
                      />
                    </div>
                  </div>
                ))}
              </div>

              <div className="severity-legend">
                <span><i className="legend-dot high-dot" /> High</span>
                <span><i className="legend-dot medium-dot" /> Medium</span>
                <span><i className="legend-dot low-dot" /> Low</span>
              </div>
            </section>
          </div>

          <p className="muted analytics-scope-note">
            Analytics focuses on issue categories and severity. Team-wide review
            quality trends and developer comparisons are available in Team Quality;
            individual contribution history is available in Developer Activity.
          </p>
        </>
      )}
    </div>
  );
}

export default Analytics;
