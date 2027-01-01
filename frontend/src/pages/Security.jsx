
import { useCallback, useEffect, useMemo, useState } from "react";
import {
  ShieldCheck,
  ShieldAlert,
  ShieldX,
  RefreshCw,
  Search,
  AlertTriangle,
  CheckCircle2,
  Clock3,
  ScanSearch,
} from "lucide-react";
import api from "../services/api";
import { formatRecommendation } from "../utils/formatRecommendation";
import "./Security.css";

function getErrorMessage(error) {
  return (
    error?.response?.data?.message ||
    error?.response?.data?.error ||
    (error?.response?.status === 404
      ? "The security API endpoint was not found. Check that the backend security controller is implemented."
      : error?.response?.status === 401
      ? "Your session has expired. Please sign in again."
      : error?.code === "ERR_NETWORK"
      ? "Cannot connect to the backend. Make sure it is running."
      : error?.message || "Unable to complete the security request.")
  );
}

function formatDate(value) {
  if (!value) return "Not available";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? "Not available" : date.toLocaleString();
}

function severityClass(value) {
  return String(value || "LOW").toLowerCase();
}

function riskLabel(score) {
  if (score >= 75) return "Critical";
  if (score >= 50) return "High";
  if (score >= 25) return "Moderate";
  return "Low";
}

export default function Security() {
  const [repositories, setRepositories] = useState([]);
  const [selectedRepositoryId, setSelectedRepositoryId] = useState("");
  const [scan, setScan] = useState(null);
  const [riskAssessment, setRiskAssessment] = useState(null);
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(true);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [search, setSearch] = useState("");
  const [severityFilter, setSeverityFilter] = useState("ALL");

  const selectedRepository = repositories.find(
    (repository) => String(repository.id) === String(selectedRepositoryId)
  );

  const loadRepositories = useCallback(async () => {
    setLoading(true);
    setError("");

    try {
      const response = await api.get("/repositories");
      const items = Array.isArray(response.data) ? response.data : [];
      setRepositories(items);

      setSelectedRepositoryId((current) => {
        if (items.some((item) => String(item.id) === String(current))) {
          return current;
        }
        return items.length ? String(items[0].id) : "";
      });
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  const loadScanData = useCallback(async (repositoryId) => {
    if (!repositoryId) {
      setScan(null);
      setRiskAssessment(null);
      setHistory([]);
      return;
    }

    setError("");

    try {
      const [latestResponse, historyResponse, riskResponse] = await Promise.all([
        api.get(`/security/repositories/${repositoryId}/latest`),
        api.get(`/security/repositories/${repositoryId}/history`),
        api.get(`/risk/repositories/${repositoryId}`),
      ]);

      setScan(latestResponse.data || null);
      setRiskAssessment(riskResponse.data || null);
      setHistory(Array.isArray(historyResponse.data) ? historyResponse.data : []);
    } catch (err) {
      if (err?.response?.status === 404) {
        setScan(null);
        setRiskAssessment(null);
        setHistory([]);
      } else {
        setError(getErrorMessage(err));
      }
    }
  }, []);

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    loadRepositories();
  }, [loadRepositories]);

  useEffect(() => {
    if (selectedRepositoryId) {
      // eslint-disable-next-line react-hooks/set-state-in-effect
      loadScanData(selectedRepositoryId);
    } else {
      setScan(null);
      setRiskAssessment(null);
      setHistory([]);
    }
  }, [selectedRepositoryId, loadScanData]);

  async function handleScan() {
    if (!selectedRepositoryId) return;

    setScanning(true);
    setError("");
    setSuccess("");

    try {
      await api.post(
        `/security/repositories/${selectedRepositoryId}/scan`
      );

      await loadScanData(selectedRepositoryId);
      setSuccess("Security scan completed successfully.");
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setScanning(false);
    }
  }

  const findings = useMemo(() => {
    const source = scan?.findings;
    const items = Array.isArray(source) ? source : [];

    return items.filter((finding) => {
      const matchesSearch = [
        finding.title,
        finding.message,
        finding.description,
        finding.file,
        finding.filePath,
        finding.rule,
        finding.type,
      ]
        .filter(Boolean)
        .join(" ")
        .toLowerCase()
        .includes(search.toLowerCase());

      const matchesSeverity =
        severityFilter === "ALL" ||
        String(finding.severity || "").toUpperCase() === severityFilter;

      return matchesSearch && matchesSeverity;
    });
  }, [scan, search, severityFilter]);

  const riskScore = Number(riskAssessment?.riskScore ?? scan?.riskScore ?? 0);
  const criticalCount = Number(scan?.criticalCount || 0);
  const highCount = Number(scan?.highCount || 0);
  const mediumCount = Number(scan?.mediumCount || 0);
  const lowCount = Number(scan?.lowCount || 0);
  const totalFindings =
    criticalCount + highCount + mediumCount + lowCount;

  return (
    <div className="page-content security-page">
      <div className="welcome-row security-heading">
        <div>
          <p className="eyebrow">REPOSITORY PROTECTION</p>
          <h2>Security Intelligence</h2>
          <p className="muted">
            Identify potential security risks and vulnerable coding patterns
            across your connected repositories.
          </p>
        </div>

        <button
          type="button"
          className="secondary-button"
          onClick={() => {
            loadRepositories();
            if (selectedRepositoryId) loadScanData(selectedRepositoryId);
          }}
          disabled={loading || scanning}
        >
          <RefreshCw size={16} />
          Refresh
        </button>
      </div>

      {error && <div className="security-message error">{error}</div>}
      {success && <div className="security-message success">{success}</div>}

      <section className="security-toolbar">
        <div className="security-repository-select">
          <label htmlFor="security-repository">Repository</label>
          <select
            id="security-repository"
            value={selectedRepositoryId}
            onChange={(event) => setSelectedRepositoryId(event.target.value)}
            disabled={loading || repositories.length === 0 || scanning}
          >
            {repositories.length === 0 && (
              <option value="">No connected repositories</option>
            )}
            {repositories.map((repository) => (
              <option key={repository.id} value={repository.id}>
                {repository.fullName || repository.repoName || `Repository ${repository.id}`}
              </option>
            ))}
          </select>
        </div>

        <button
          type="button"
          className="security-scan-button"
          onClick={handleScan}
          disabled={!selectedRepositoryId || scanning || loading}
        >
          {scanning ? (
            <>
              <RefreshCw size={17} className="security-spin" />
              Scanning...
            </>
          ) : (
            <>
              <ScanSearch size={17} />
              Run Security Scan
            </>
          )}
        </button>
      </section>

      {!loading && repositories.length === 0 && (
        <div className="security-empty">
          <ShieldCheck size={34} />
          <h3>No repositories connected</h3>
          <p>Connect a GitHub repository before running a security scan.</p>
        </div>
      )}

      {loading ? (
        <div className="security-empty">Loading repositories...</div>
      ) : selectedRepositoryId ? (
        <>
          <section className="security-overview">
            <article className="security-risk-card">
              <div className="security-card-heading">
                <div>
                  <span className="security-card-label">Repository risk score</span>
                  <h3>{selectedRepository?.fullName || "Selected repository"}</h3>
                </div>
                <ShieldCheck size={22} />
              </div>

              <div className="security-risk-content">
                <div
                  className={`security-risk-circle ${riskLabel(riskScore).toLowerCase()}`}
                  style={{ "--risk-score": `${Math.min(100, Math.max(0, riskScore))}%` }}
                >
                  <div>
                    <strong>{riskScore}</strong>
                    <span>/ 100</span>
                  </div>
                </div>

                <div className="security-risk-description">
                  <span className={`security-risk-tag ${riskLabel(riskScore).toLowerCase()}`}>
                    {scan ? riskLabel(riskScore) : "Not scanned"}
                  </span>
                  <p>
                    {scan
                      ? "Risk score based on the security findings detected in the latest scan."
                      : "Run a security scan to calculate the repository risk score."}
                  </p>
                  <small>
                    Last scanned: {formatDate(scan?.scannedAt)}
                  </small>
                </div>
              </div>
            </article>

            <article className="security-stat-card critical">
              <div className="security-stat-icon"><ShieldX size={19} /></div>
              <span>Critical</span>
              <strong>{criticalCount}</strong>
              <small>Immediate attention</small>
            </article>

            <article className="security-stat-card high">
              <div className="security-stat-icon"><ShieldAlert size={19} /></div>
              <span>High</span>
              <strong>{highCount}</strong>
              <small>High-priority risks</small>
            </article>

            <article className="security-stat-card medium">
              <div className="security-stat-icon"><AlertTriangle size={19} /></div>
              <span>Medium</span>
              <strong>{mediumCount}</strong>
              <small>Should be reviewed</small>
            </article>

            <article className="security-stat-card low">
              <div className="security-stat-icon"><CheckCircle2 size={19} /></div>
              <span>Low</span>
              <strong>{lowCount}</strong>
              <small>Minor concerns</small>
            </article>
          </section>

          {riskAssessment && (
            <section className="security-section security-risk-factors">
              <div className="security-section-heading"><div><h3>Risk assessment breakdown</h3><p>Weighted findings from the latest completed source analysis.</p></div><ShieldAlert size={20}/></div>
              <div className="security-risk-factor-grid">
                {(riskAssessment.riskFactors || []).map((factor, index) => <article key={`${factor.name}-${index}`}><strong>{factor.name}</strong><span>{factor.count !== undefined ? `${factor.count} finding(s) × weight ${factor.weight}` : factor.detail}</span>{factor.contribution !== undefined && <b>+{factor.contribution} risk points</b>}</article>)}
              </div>
              {riskAssessment.recommendations?.length > 0 && <ul className="security-risk-recommendations">{riskAssessment.recommendations.map((item, index) => <li key={index}>{item}</li>)}</ul>}
            </section>
          )}

          <section className="security-section">
            <div className="security-section-heading">
              <div>
                <h3>Security Findings</h3>
                <p>
                  {totalFindings} finding{totalFindings === 1 ? "" : "s"} detected
                  in the latest scan
                </p>
              </div>
            </div>

            <div className="security-finding-toolbar">
              <div className="security-search">
                <Search size={16} />
                <input
                  type="search"
                  placeholder="Search findings, rules or files..."
                  value={search}
                  onChange={(event) => setSearch(event.target.value)}
                />
              </div>

              <select
                value={severityFilter}
                onChange={(event) => setSeverityFilter(event.target.value)}
                aria-label="Filter findings by severity"
              >
                <option value="ALL">All severities</option>
                <option value="CRITICAL">Critical</option>
                <option value="HIGH">High</option>
                <option value="MEDIUM">Medium</option>
                <option value="LOW">Low</option>
              </select>
            </div>

            {!scan ? (
              <div className="security-empty compact">
                <ScanSearch size={28} />
                <h3>No security scan available</h3>
                <p>Run a scan to see potential security issues in this repository.</p>
              </div>
            ) : findings.length === 0 ? (
              <div className="security-empty compact">
                <CheckCircle2 size={28} />
                <h3>No matching findings</h3>
                <p>
                  {totalFindings === 0
                    ? "No findings were returned by the latest scan."
                    : "Try changing your search or severity filter."}
                </p>
              </div>
            ) : (
              <div className="security-findings-list">
                {findings.map((finding, index) => (
                  <article
                    className="security-finding"
                    key={finding.id || `${finding.rule || finding.title}-${index}`}
                  >
                    <div className={`security-severity-icon ${severityClass(finding.severity)}`}>
                      <ShieldAlert size={18} />
                    </div>

                    <div className="security-finding-main">
                      <div className="security-finding-title-row">
                        <h4>
                          {finding.title ||
                            finding.rule ||
                            finding.type ||
                            "Security finding"}
                        </h4>
                        <span className={`security-severity ${severityClass(finding.severity)}`}>
                          {finding.severity || "LOW"}
                        </span>
                      </div>

                      {finding.category && <small className="security-finding-category">{finding.category}{finding.cwe ? ` · ${finding.cwe}` : ""}</small>}
                      <p>
                        {finding.message ||
                          finding.description ||
                          "Potential security issue detected."}
                      </p>

                      {(finding.file || finding.filePath) && (
                        <code>{finding.file || finding.filePath}</code>
                      )}

                      {finding.recommendation && (
                        <div className="security-recommendation">
                          <strong>Recommendation:</strong>{" "}
                          <span title={finding.recommendation}>
                            {formatRecommendation(finding.recommendation)}
                          </span>
                        </div>
                      )}
                    </div>
                  </article>
                ))}
              </div>
            )}
          </section>

          <section className="security-section security-history-section">
            <div className="security-section-heading">
              <div>
                <h3>Scan History</h3>
                <p>Previous security scans for this repository</p>
              </div>
              <Clock3 size={20} />
            </div>

            {history.length === 0 ? (
              <p className="security-history-empty">
                No previous scans are available.
              </p>
            ) : (
              <div className="security-history-list">
                {history.map((item, index) => (
                  <div className="security-history-row" key={item.id || index}>
                    <div>
                      <strong>{formatDate(item.scannedAt)}</strong>
                      <span>{item.filesScanned || 0} files scanned</span>
                    </div>
                    <div className="security-history-result">
                      <span className={`security-risk-tag ${riskLabel(Number(item.riskScore || 0)).toLowerCase()}`}>
                        {riskLabel(Number(item.riskScore || 0))}
                      </span>
                      <strong>{Number(item.riskScore || 0)} / 100</strong>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>

          <p className="security-disclaimer">
            Security Intelligence uses pattern-based checks to identify potential
            risks. It is not a substitute for a full SAST assessment, dependency
            vulnerability database, or professional security audit.
          </p>
        </>
      ) : null}
    </div>
  );
}
