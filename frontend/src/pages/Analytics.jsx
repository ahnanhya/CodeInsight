
import { useEffect, useState } from "react";
import { ChartNoAxesCombined, RefreshCw } from "lucide-react";
import {
  getIssueTypeAnalytics,
  getSeverityAnalytics,
} from "../services/api";

function Analytics() {
  const [issueTypes, setIssueTypes] = useState({});
  const [severity, setSeverity] = useState({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const loadAnalytics = async () => {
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
      setError("Unable to load analytics. Check your backend API paths.");
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
  // eslint-disable-next-line react-hooks/set-state-in-effect
  loadAnalytics();
}, []);

  const issueEntries = Object.entries(issueTypes).filter(
    ([, value]) => Number(value) >= 0
  );

  const maxIssue = Math.max(1, ...issueEntries.map(([, value]) => Number(value)));

  const severityEntries = [
    { name: "HIGH", value: Number(severity.HIGH || 0) },
    { name: "MEDIUM", value: Number(severity.MEDIUM || 0) },
    { name: "LOW", value: Number(severity.LOW || 0) },
  ];

  const maxSeverity = Math.max(
    1,
    ...severityEntries.map((item) => item.value)
  );

  return (
    <div className="page-content">
      <div className="welcome-row">
        <div>
          <p className="eyebrow">CODE QUALITY INSIGHTS</p>
          <h2>Analytics</h2>
          <p className="muted">
            Understand common code issues and their severity distribution.
          </p>
        </div>

        <button className="secondary-button" onClick={loadAnalytics}>
          <RefreshCw size={16} /> Refresh
        </button>
      </div>

      {error && <div className="error-message">{error}</div>}

      {loading ? (
        <div className="empty-state">Loading analytics...</div>
      ) : (
        <>
          <div className="analytics-grid">
            <section className="chart-card">
              <div className="chart-heading">
                <div>
                  <h3>Issues by Type</h3>
                  <p className="muted">Distribution of detected Java issues.</p>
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
                        <strong>{value}</strong>
                      </div>
                      <div className="bar-track">
                        <div
                          className="bar-fill purple-fill"
                          style={{
                            width: `${(Number(value) / maxIssue) * 100}%`,
                          }}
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
                  <p className="muted">Findings grouped by severity.</p>
                </div>
                <ChartNoAxesCombined size={21} />
              </div>

              <div className="severity-chart">
                {severityEntries.map((item) => (
                  <div className="bar-item" key={item.name}>
                    <div className="bar-label">
                      <span>{item.name}</span>
                      <strong>{item.value}</strong>
                    </div>
                    <div className="bar-track">
                      <div
                        className={`bar-fill ${item.name.toLowerCase()}-fill`}
                        style={{
                          width: `${(item.value / maxSeverity) * 100}%`,
                        }}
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
        </>
      )}
    </div>
  );
}

export default Analytics;
