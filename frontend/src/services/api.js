
import axios from "axios";

const api = axios.create({
  baseURL: "http://localhost:8080/api",
  headers: {
    "Content-Type": "application/json",
  },
});

// Attach JWT authentication to API requests.
api.interceptors.request.use(
  (config) => {
    const token = sessionStorage.getItem("codelens_token");

    if (!config.headers) {
      config.headers = {};
    }

    config.headers.Authorization = token
      ? `Bearer ${token}`
      : undefined;

    return config;
  },
  (error) => Promise.reject(error)
);

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error?.response?.status === 401) {
      sessionStorage.removeItem("codelens_token");
      sessionStorage.removeItem("codelens_user");

      if (window.location.pathname !== "/login") {
        window.location.assign("/login");
      }
    }

    return Promise.reject(error);
  }
);

// Dashboard
export const getDashboardStats = () =>
  api.get("/dashboard/stats");

// Code reviews
export const getAllReviews = () =>
  api.get("/reviews");

export const getReviewById = (id) =>
  api.get(`/reviews/${id}`);

export const createReview = (review) =>
  api.post("/reviews", review);

export const deleteReview = (id) =>
  api.delete(`/reviews/${id}`);

// Code findings
export const getAllFindings = () =>
  api.get("/findings");

export const getMyRepositories = () =>
  api.get("/repositories");

export const getRepositoryFindings = (repositoryName) =>
  api.get("/findings/repository", {
    params: { repositoryName },
  });

// Repository analysis
export const analyzeConnectedRepository = (id, branch) =>
  api.post(`/repositories/${id}/analyze`, null, {
    params: branch ? { branch } : {},
  });

// Analytics
export const getIssueTypeAnalytics = () =>
  api.get("/analytics/issue-types");

export const getSeverityAnalytics = () =>
  api.get("/analytics/severity");

export const getQualityTrends = (repositoryName = "") =>
  api.get("/analytics/quality-trends", {
    params: repositoryName ? { repositoryName } : {},
  });

// GitHub pull request analysis
export const analyzePullRequest = (
  reviewId,
  pullRequestNumber
) =>
  api.post(
    `/github/analyze/${reviewId}/${pullRequestNumber}`
  );

// ======================================
// REPOSITORY SECURITY INTELLIGENCE
// ======================================

// Run security scan
export const scanRepositorySecurity = (repositoryId, branch) =>
  api.post(
    `/security/repositories/${repositoryId}/scan`,
    null,
    {
      params: branch ? { branch } : {},
    }
  );

// Get latest security scan
export const getLatestSecurityScan = (repositoryId) =>
  api.get(
    `/security/repositories/${repositoryId}/latest`
  );

// Get previous security scan history
export const getSecurityScanHistory = (repositoryId) =>
  api.get(
    `/security/repositories/${repositoryId}/history`
  );

export default api;


// Advanced repository risk and cross-repository comparison
export const getRepositoryRisk = (repositoryId) => api.get(`/risk/repositories/${repositoryId}`);
export const getCrossRepositoryRisk = () => api.get("/risk/cross-repository");

// Git branch management and push analysis
export const getGitBranches = (repositoryId) => api.get(`/git/repositories/${repositoryId}/branches`);
export const getGitTree = (repositoryId, branch) => api.get(`/git/repositories/${repositoryId}/tree`, { params: { branch } });
export const getGitFile = (repositoryId, branch, path) => api.get(`/git/repositories/${repositoryId}/file`, { params: { branch, path } });
export const commitGitFiles = (repositoryId, payload) => api.post(`/git/repositories/${repositoryId}/commit`, payload);
export const createGitBranch = (repositoryId, payload) => api.post(`/git/repositories/${repositoryId}/branches`, payload);
export const deleteGitBranch = (repositoryId, branch) => api.delete(`/git/repositories/${repositoryId}/branches`, { params: { branch } });
