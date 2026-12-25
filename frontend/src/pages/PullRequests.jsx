
import { useEffect, useState } from "react";
import { useLocation } from "react-router-dom";
import { GitPullRequest, Play, RefreshCw } from "lucide-react";
import {
  getAllReviews,
  createReview,
  analyzePullRequest,
} from "../services/api";

function getAnalysisErrorMessage(error) {
  const responseMessage =
    error?.response?.data?.message ||
    error?.response?.data?.detail ||
    error?.response?.data?.error;

  if (responseMessage) return responseMessage;

  if ([401, 403].includes(error?.response?.status)) {
    return "Your CodeInsight session was denied by the backend. Sign out and sign back in, then try again.";
  }

  if (error?.code === "ERR_NETWORK") {
    return "Could not reach the backend. Make sure the CodeInsight server is running.";
  }

  return error?.message || "Pull Request analysis failed.";
}

function PullRequests() {
  const location = useLocation();
  const [repository, setRepository] = useState("ahnanhya/CodeInsight");
  const [prNumber, setPrNumber] = useState("1");
  const [reviews, setReviews] = useState([]);
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const globalSearch = String(location.state?.globalSearch || "").toLowerCase();
  const recentReviews = [...reviews]
    .filter((review) => !globalSearch || [
      review.repositoryName,
      review.pullRequestNumber,
      review.status,
    ].some((value) => String(value || "").toLowerCase().includes(globalSearch)))
    .sort((a, b) => {
      const aCreatedAt = Date.parse(a.createdAt || "");
      const bCreatedAt = Date.parse(b.createdAt || "");
      const aTimestamp = Number.isFinite(aCreatedAt) ? aCreatedAt : 0;
      const bTimestamp = Number.isFinite(bCreatedAt) ? bCreatedAt : 0;

      return bTimestamp - aTimestamp || Number(b.id || 0) - Number(a.id || 0);
    })
    .slice(0, 10);

  const loadReviews = async () => {
    try {
      const response = await getAllReviews();
      setReviews(Array.isArray(response.data) ? response.data : []);
    } catch (err) {
      setError("Unable to load reviews. Check the backend connection.");
      console.error(err);
    }
  };

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    loadReviews();
  }, []);

  const handleAnalyze = async (e) => {
    e.preventDefault();
    setLoading(true);
    setMessage("");
    setError("");

    try {
      if (!repository.trim() || !/^\d+$/.test(prNumber)) {
        throw new Error("Enter a valid repository and Pull Request number.");
      }

      const reviewResponse = await createReview({
        repositoryName: repository.trim(),
        pullRequestNumber: Number(prNumber),
        status: "PENDING",
      });

      const review = reviewResponse.data;

      if (!review?.id) {
        throw new Error("Review was created, but no review ID was returned.");
      }

      await analyzePullRequest(review.id, Number(prNumber));

      setMessage(`Pull Request #${prNumber} analysis completed successfully.`);
      await loadReviews();
    } catch (err) {
      setError(getAnalysisErrorMessage(err));
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="page-content">
      <div className="welcome-row">
        <div>
          <p className="eyebrow">GITHUB INTEGRATION</p>
          <h2>Pull Request Analysis</h2>
          <p className="muted">
            Analyze Java changes from your GitHub repository.
          </p>
        </div>

        <button className="secondary-button" onClick={loadReviews}>
          <RefreshCw size={16} /> Refresh
        </button>
      </div>

      <div className="form-card">
        <div className="form-heading">
          <div className="form-icon"><GitPullRequest size={23} /></div>
          <div>
            <h3>Analyze a GitHub Pull Request</h3>
            <p className="muted">Enter the repository and Pull Request details.</p>
          </div>
        </div>

        <form onSubmit={handleAnalyze}>
          <label>GitHub Repository</label>
          <input
            value={repository}
            onChange={(e) => setRepository(e.target.value)}
            placeholder="owner/repository"
            required
          />

          <label>Pull Request Number</label>
          <input
            type="number"
            min="1"
            value={prNumber}
            onChange={(e) => setPrNumber(e.target.value)}
            placeholder="Enter PR number"
            required
          />

          <button className="primary-button" type="submit" disabled={loading}>
            <Play size={17} />
            {loading ? "Analyzing..." : "Start Code Analysis"}
          </button>
        </form>

        {message && <div className="success-message">{message}</div>}
        {error && <div className="error-message">{error}</div>}
      </div>

      <div className="section-heading">
        <div>
          <h2>Review History</h2>
          <p className="muted">Latest 10 analyses, newest first.</p>
        </div>
      </div>

      <div className="table-card">
        <div className="table-scroll">
          <table>
            <thead>
              <tr>
                <th>Repository</th>
                <th>PR Number</th>
                <th>Status</th>
                <th>Quality Score</th>
                <th>Created</th>
              </tr>
            </thead>
            <tbody>
              {recentReviews.map((review) => (
                <tr key={review.id}>
                  <td className="repo-name">{review.repositoryName}</td>
                  <td>#{review.pullRequestNumber}</td>
                  <td>
                    <span className={`status ${String(review.status || "UNKNOWN").toLowerCase()}`}>
                      {review.status || "UNKNOWN"}
                    </span>
                  </td>
                  <td>
                    {review.qualityScore == null ? "—" : `${review.qualityScore}%`}
                  </td>
                  <td>
                    {review.createdAt
                      ? new Date(review.createdAt).toLocaleDateString()
                      : "—"}
                  </td>
                </tr>
              ))}

              {recentReviews.length === 0 && (
                <tr><td colSpan="5" className="empty-state">No reviews available.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}

export default PullRequests;
