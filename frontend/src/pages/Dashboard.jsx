
import { useEffect, useState } from "react";
import {
  GitPullRequest,
  Bug,
  ShieldCheck,
  Activity,
  ArrowUpRight,
  RefreshCw,
} from "lucide-react";

import StatCard from "../components/StatCard";
import { getDashboardStats, getAllReviews } from "../services/api";

function Dashboard() {
  const [stats, setStats] = useState({
    totalReviews: 0,
    totalFindings: 0,
    averageQualityScore: 0,
  });

  const [reviews, setReviews] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const loadDashboard = async () => {
    setLoading(true);
    setError("");

    try {
      const [statsResponse, reviewsResponse] = await Promise.all([
        getDashboardStats(),
        getAllReviews(),
      ]);

      setStats(statsResponse.data || {});
      setReviews(
        Array.isArray(reviewsResponse.data) ? reviewsResponse.data : []
      );
    } catch (err) {
      setError("Unable to load dashboard data. Check your backend connection and API paths.");
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    loadDashboard();
  }, []);

  return (
    <div className="page-content">
      <div className="welcome-row">
        <div>
          <p className="eyebrow">OVERVIEW</p>
          <h2>Welcome to CodeInsight 👋</h2>
          <p className="muted">
            Monitor GitHub development activity, Java code quality and team contributions.
          </p>
        </div>

        <button className="secondary-button" onClick={loadDashboard}>
          <RefreshCw size={16} /> Refresh
        </button>
      </div>

      {error && <div className="error-message">{error}</div>}

      <div className="stats-grid">
        <StatCard
          title="Total Reviews"
          value={loading ? "..." : stats.totalReviews ?? 0}
          subtitle="Reviews recorded"
          icon={GitPullRequest}
          color="purple"
        />

        <StatCard
          title="Total Findings"
          value={loading ? "..." : stats.totalFindings ?? 0}
          subtitle="Issues detected"
          icon={Bug}
          color="orange"
        />

        <StatCard
          title="Average Quality"
          value={loading ? "..." : `${Number(stats.averageQualityScore ?? 0).toFixed(1)}%`}
          subtitle="Across recorded reviews"
          icon={ShieldCheck}
          color="green"
        />

        <StatCard
          title="Workspace"
          value="Connected"
          subtitle="GitHub repositories linked"
          icon={Activity}
          color="blue"
        />
      </div>

      <div className="section-heading">
        <div>
          <h2>Recent Code Reviews</h2>
          <p className="muted">Your latest recorded reviews.</p>
        </div>
      </div>

      <div className="table-card">
        {loading ? (
          <div className="empty-state">Loading reviews...</div>
        ) : reviews.length === 0 ? (
          <div className="empty-state">No reviews found.</div>
        ) : (
          <div className="table-scroll">
            <table>
              <thead>
                <tr>
                  <th>Repository</th>
                  <th>Pull Request</th>
                  <th>Status</th>
                  <th>Quality Score</th>
                  <th>Date</th>
                </tr>
              </thead>

              <tbody>
                {reviews.slice(0, 8).map((review) => (
                  <tr key={review.id}>
                    <td className="repo-name">{review.repositoryName}</td>
                    <td>#{review.pullRequestNumber}</td>
                    <td>
                      <span className={`status ${String(review.status || "UNKNOWN").toLowerCase()}`}>
                        {review.status || "UNKNOWN"}
                      </span>
                    </td>
                    <td>
                      {review.qualityScore == null
                        ? "—"
                        : `${review.qualityScore}%`}
                    </td>
                    <td>
                      {review.createdAt
                        ? new Date(review.createdAt).toLocaleDateString()
                        : "—"}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <div className="info-banner">
        <div className="info-banner-icon"><Activity size={22} /></div>
        <div>
          <h3>Intelligent Project Analysis</h3>
          <p>
            CodeInsight checks Java code for quality issues, provides AI-powered
            recommendations and monitors review results.
          </p>
        </div>
        <ArrowUpRight size={20} />
      </div>
    </div>
  );
}

export default Dashboard;
