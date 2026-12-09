import { useEffect, useState } from "react";
import {
  ChartNoAxesCombined,
  RefreshCw,
  TrendingUp,
  TrendingDown,
  Minus,
  Activity,
  BarChart3,
} from "lucide-react";

import {
  getIssueTypeAnalytics,
  getSeverityAnalytics,
  getQualityTrends,
} from "../services/api";

function Analytics() {
  const [issueTypes, setIssueTypes] = useState({});
  const [severity, setSeverity] = useState({});
  const [qualityData, setQualityData] = useState({
    summary: {},
    history: [],
  });

  const [repositories, setRepositories] = useState([]);
  const [selectedRepository, setSelectedRepository] = useState("");

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const loadAnalytics = async (repositoryName = selectedRepository) => {
    setLoading(true);
    setError("");

    try {
      const [issueResponse, severityResponse, qualityResponse] =
        await Promise.all([
          getIssueTypeAnalytics(),
          getSeverityAnalytics(),
          getQualityTrends(repositoryName),
        ]);

      setIssueTypes(issueResponse.data || {});
      setSeverity(severityResponse.data || {});

      const trendData = qualityResponse.data || {
        summary: {},
        history: [],
      };

      setQualityData(trendData);

      // Keep the complete repository list available for filtering.
      if (!repositoryName) {
        const uniqueRepositories = [
          ...new Set(
            (trendData.history || [])
              .map((item) => item.repositoryName)
              .filter(Boolean)
          ),
        ];

        setRepositories(uniqueRepositories);
      }
    } catch (err) {
      setError("Unable to load analytics. Check your backend API paths.");
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    loadAnalytics("");
  }, []);

  const handleRepositoryChange = (event) => {
    const repositoryName = event.target.value;
    setSelectedRepository(repositoryName);
    loadAnalytics(repositoryName);
  };

  const issueEntries = Object.entries(issueTypes).filter(
    ([, value]) => Number(value) >= 0
  );

  const maxIssue = Math.max(
    1,
    ...issueEntries.map(([, value]) => Number(value))
  );

  const severityEntries = [
    { name: "HIGH", value: Number(severity.HIGH || 0) },
    { name: "MEDIUM", value: Number(severity.MEDIUM || 0) },
    { name: "LOW", value: Number(severity.LOW || 0) },
  ];

  const maxSeverity = Math.max(
    1,
    ...severityEntries.map((item) => item.value)
  );

  const summary = qualityData.summary || {};
  const history = qualityData.history || [];

  const formatScore = (score) =>
    score === null || score === undefined
      ? "—"
      : `${Number(score).toFixed(2)}%`;

  const formatDate = (date) => {
    if (!date) return "—";

    return new Date(date).toLocaleString();
  };

  const getTrendIcon = () => {
    if (summary.trendDirection === "IMPROVING") {
      return <TrendingUp size={18} />;
    }

    if (summary.trendDirection === "DECLINING") {
      return <TrendingDown size={18} />;
    }

    return <Minus size={18} />;
  };

  const getTrendColor = () => {
    if (summary.trendDirection === "IMPROVING") return "#16a34a";
    if (summary.trendDirection === "DECLINING") return "#dc2626";
    return "#64748b";
  };

  const trendPoints = history.filter(
    (item) =>
      item.qualityScore !== null &&
      item.qualityScore !== undefined
  );

  const chartWidth = 800;
  const chartHeight = 260;
  const chartPadding = 40;

  const getChartCoordinates = () => {
    if (trendPoints.length === 0) return [];

    const usableWidth = chartWidth - chartPadding * 2;
    const usableHeight = chartHeight - chartPadding * 2;

    return trendPoints.map((item, index) => {
      const x =
        trendPoints.length === 1
          ? chartWidth / 2
          : chartPadding +
            (index / (trendPoints.length - 1)) * usableWidth;

      const score = Math.max(
        0,
        Math.min(100, Number(item.qualityScore))
      );

      const y =
        chartHeight -
        chartPadding -
        (score / 100) * usableHeight;

      return {
        x,
        y,
        score,
        id: item.reviewId,
        label: `Review #${item.reviewId}`,
      };
    });
  };

  const coordinates = getChartCoordinates();

  const chartLine = coordinates
    .map((point) => `${point.x},${point.y}`)
    .join(" ");

  const cardStyle = {
    background: "var(--card-bg, #ffffff)",
    border: "1px solid var(--border-color, #e5e7eb)",
    borderRadius: "12px",
    padding: "20px",
    minWidth: 0,
  };

  const metricLabelStyle = {
    color: "var(--muted-text, #64748b)",
    fontSize: "13px",
    marginBottom: "10px",
  };

  const metricValueStyle = {
    fontSize: "26px",
    fontWeight: 700,
    color: "var(--text-color, #111827)",
    margin: 0,
  };

  return (
    <div className="page-content">
      <div className="welcome-row">
        <div>
          <p className="eyebrow">CODE QUALITY INSIGHTS</p>
          <h2>Analytics</h2>
          <p className="muted">
            Monitor code quality, historical scores, and detected issues.
          </p>
        </div>

        <button
          className="secondary-button"
          onClick={() => loadAnalytics()}
          disabled={loading}
        >
          <RefreshCw size={16} /> Refresh
        </button>
      </div>

      {error && <div className="error-message">{error}</div>}

      {loading ? (
        <div className="empty-state">Loading analytics...</div>
      ) : (
        <>
          {/* QUALITY SUMMARY */}

          <div style={{ marginBottom: "24px" }}>
            <div className="chart-heading">
              <div>
                <h3>Quality Overview</h3>
                <p className="muted">
                  Historical quality performance across completed reviews.
                </p>
              </div>

              <Activity size={21} />
            </div>

            <div
              style={{
                display: "grid",
                gridTemplateColumns: "repeat(auto-fit, minmax(170px, 1fr))",
                gap: "16px",
                marginTop: "16px",
              }}
            >
              <div style={cardStyle}>
                <p style={metricLabelStyle}>Total Analyses</p>
                <p style={metricValueStyle}>
                  {summary.totalAnalyses ?? 0}
                </p>
              </div>

              <div style={cardStyle}>
                <p style={metricLabelStyle}>Latest Quality Score</p>
                <p style={metricValueStyle}>
                  {formatScore(summary.latestScore)}
                </p>
              </div>

              <div style={cardStyle}>
                <p style={metricLabelStyle}>Average Score</p>
                <p style={metricValueStyle}>
                  {formatScore(summary.averageScore)}
                </p>
              </div>

              <div style={cardStyle}>
                <p style={metricLabelStyle}>Highest Score</p>
                <p style={metricValueStyle}>
                  {formatScore(summary.highestScore)}
                </p>
              </div>

              <div style={cardStyle}>
                <p style={metricLabelStyle}>Lowest Score</p>
                <p style={metricValueStyle}>
                  {formatScore(summary.lowestScore)}
                </p>
              </div>

              <div className="quality-metric-card" style={cardStyle}>
                <p style={metricLabelStyle}>Quality Trend</p>

                <div
                  style={{
                    display: "flex",
                    alignItems: "center",
                    gap: "8px",
                    color: getTrendColor(),
                    fontSize: "19px",
                    fontWeight: 700,
                  }}
                >
                  {getTrendIcon()}
                  {summary.trendDirection || "—"}
                </div>

                <p className="muted" style={{ fontSize: "12px" }}>
                  Score change:{" "}
                  {summary.scoreChange === null ||
                  summary.scoreChange === undefined
                    ? "—"
                    : `${Number(summary.scoreChange) > 0 ? "+" : ""}${Number(
                        summary.scoreChange
                      ).toFixed(2)}`}
                </p>
              </div>
            </div>
          </div>

          {/* QUALITY TREND CHART */}

          <section className="chart-card" style={{ marginBottom: "24px" }}>
            <div className="chart-heading">
              <div>
                <h3>Quality Score History</h3>
                <p className="muted">
                  Track how code quality changes across analyses.
                </p>
              </div>

              <TrendingUp size={21} />
            </div>

            {coordinates.length === 0 ? (
              <div className="empty-state">
                No quality history available.
              </div>
            ) : (
              <div style={{ width: "100%", overflowX: "auto" }}>
                <svg
                  viewBox={`0 0 ${chartWidth} ${chartHeight}`}
                  role="img"
                  aria-label="Quality score history line chart"
                  style={{
                    width: "100%",
                    minWidth: "500px",
                    height: "auto",
                    marginTop: "20px",
                  }}
                >
                  {[0, 25, 50, 75, 100].map((score) => {
                    const y =
                      chartHeight -
                      chartPadding -
                      (score / 100) *
                        (chartHeight - chartPadding * 2);

                    return (
                      <g key={score}>
                        <line
                          x1={chartPadding}
                          y1={y}
                          x2={chartWidth - chartPadding}
                          y2={y}
                          stroke="var(--border-color, #e5e7eb)"
                          strokeDasharray="4 4"
                        />

                        <text
                          x="5"
                          y={y + 4}
                          fill="var(--muted-text, #64748b)"
                          fontSize="12"
                        >
                          {score}
                        </text>
                      </g>
                    );
                  })}

                  {coordinates.length > 1 && (
                    <polyline
                      points={chartLine}
                      fill="none"
                      stroke="#8b5cf6"
                      strokeWidth="3"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    />
                  )}

                  {coordinates.map((point) => (
                    <g key={point.id}>
                      <circle
                        cx={point.x}
                        cy={point.y}
                        r="6"
                        fill="#8b5cf6"
                        stroke="var(--card-bg, #ffffff)"
                        strokeWidth="2"
                      >
                        <title>
                          {point.label}: {point.score.toFixed(2)}%
                        </title>
                      </circle>
                    </g>
                  ))}
                </svg>

                <div className="muted" style={{ fontSize: "12px" }}>
                  Earlier analyses are on the left; newer analyses are on
                  the right. Scores are shown on a 0–100 scale.
                </div>
              </div>
            )}
          </section>

          {/* ANALYSIS HISTORY */}

          <section className="chart-card" style={{ marginBottom: "24px" }}>
            <div
              className="chart-heading"
              style={{ flexWrap: "wrap", gap: "12px" }}
            >
              <div>
                <h3>Analysis History</h3>
                <p className="muted">
                  Review previous repository analysis results.
                </p>
              </div>

              <div>
                <label
                  htmlFor="repository-filter"
                  style={{
                    display: "block",
                    fontSize: "12px",
                    marginBottom: "6px",
                  }}
                >
                  Filter Repository
                </label>

                <select
                  id="repository-filter"
                  className="quality-repository-select"
                  value={selectedRepository}
                  onChange={handleRepositoryChange}
                  style={{
                    padding: "9px 12px",
                    borderRadius: "8px",
                    border: "1px solid var(--border-color, #d1d5db)",
                    background: "var(--card-bg, #ffffff)",
                    color: "var(--text-color, #111827)",
                    maxWidth: "100%",
                  }}
                >
                  <option value="">All Repositories</option>

                  {repositories.map((repository) => (
                    <option key={repository} value={repository}>
                      {repository}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {history.length === 0 ? (
              <div className="empty-state">
                No completed analyses found for this repository.
              </div>
            ) : (
              <div style={{ overflowX: "auto", marginTop: "18px" }}>
                <table
                  style={{
                    width: "100%",
                    borderCollapse: "collapse",
                    textAlign: "left",
                    minWidth: "650px",
                  }}
                >
                  <thead>
                    <tr>
                      {[
                        "Review ID",
                        "Repository",
                        "Pull Request",
                        "Quality Score",
                        "Lines Analyzed",
                        "Date",
                      ].map((heading) => (
                        <th
                          key={heading}
                          style={{
                            padding: "12px",
                            borderBottom:
                              "1px solid var(--border-color, #e5e7eb)",
                            fontSize: "12px",
                            color: "var(--muted-text, #64748b)",
                          }}
                        >
                          {heading}
                        </th>
                      ))}
                    </tr>
                  </thead>

                  <tbody>
                    {history.map((item) => (
                      <tr key={item.reviewId}>
                        <td style={{ padding: "12px" }}>
                          #{item.reviewId}
                        </td>

                        <td style={{ padding: "12px" }}>
                          {item.repositoryName}
                        </td>

                        <td style={{ padding: "12px" }}>
                          #{item.pullRequestNumber}
                        </td>

                        <td
                          style={{
                            padding: "12px",
                            fontWeight: 700,
                          }}
                        >
                          {formatScore(item.qualityScore)}
                        </td>

                        <td style={{ padding: "12px" }}>
                          {item.analyzedLinesOfCode ?? "—"}
                        </td>

                        <td style={{ padding: "12px" }}>
                          {formatDate(item.createdAt)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          {/* EXISTING ISSUE AND SEVERITY ANALYTICS */}

          <div className="analytics-grid">
            <section className="chart-card">
              <div className="chart-heading">
                <div>
                  <h3>Issues by Type</h3>
                  <p className="muted">
                    Distribution of detected Java issues.
                  </p>
                </div>

                <ChartNoAxesCombined size={21} />
              </div>

              {issueEntries.length === 0 ? (
                <div className="empty-state">
                  No issue-type data available.
                </div>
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
                            width: `${
                              (Number(value) / maxIssue) * 100
                            }%`,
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
                  <p className="muted">
                    Findings grouped by severity.
                  </p>
                </div>

                <BarChart3 size={21} />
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
                          width: `${
                            (item.value / maxSeverity) * 100
                          }%`,
                        }}
                      />
                    </div>
                  </div>
                ))}
              </div>

              <div className="severity-legend">
                <span>
                  <i className="legend-dot high-dot" /> High
                </span>
                <span>
                  <i className="legend-dot medium-dot" /> Medium
                </span>
                <span>
                  <i className="legend-dot low-dot" /> Low
                </span>
              </div>
            </section>
          </div>
        </>
      )}
    </div>
  );
}

export default Analytics;