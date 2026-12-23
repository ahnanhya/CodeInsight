
import axios from "axios";

const api = axios.create({
  baseURL: "http://localhost:8080/api",
  headers: {
    "Content-Type": "application/json",
  },
});

// Automatically attach the JWT token to every API request.

api.interceptors.request.use(
  (config) => {
    const token = sessionStorage.getItem("codelens_token");

    if (!config.headers) {
      config.headers = {};
    }

    config.headers.Authorization = token
      ? `Bearer ${token}`
      : undefined;


    console.log("[AUTH DEBUG]", {
      method: config.method,
      url: config.url,
      tokenExists: !!token,
      headerMatchesStorage:
        config.headers.Authorization === `Bearer ${token}`,
      tokenLength: token?.length,
      headerLength: config.headers.Authorization?.length
    });

    return config;
  },
  (error) => Promise.reject(error)
);



export const getDashboardStats = () =>
  api.get("/dashboard/stats");

export const getAllReviews = () =>
  api.get("/reviews");

export const getReviewById = (id) =>
  api.get(`/reviews/${id}`);

export const createReview = (review) =>
  api.post("/reviews", review);

export const deleteReview = (id) =>
  api.delete(`/reviews/${id}`);

export const getAllFindings = () =>
  api.get("/findings");

export const getMyRepositories = () =>
  api.get("/repositories");

export const getRepositoryFindings = (repositoryName) =>
  api.get("/findings/repository", {
    params: { repositoryName },
  });

export const analyzeConnectedRepository = (id, branch) =>
  api.post(`/repositories/${id}/analyze`, null, {
    params: branch ? { branch } : {},
  });

export const getIssueTypeAnalytics = () =>
  api.get("/analytics/issue-types");

export const getSeverityAnalytics = () =>
  api.get("/analytics/severity");

export const getQualityTrends = (repositoryName = "") =>
  api.get("/analytics/quality-trends", {
    params: repositoryName ? { repositoryName } : {},
  });

export const analyzePullRequest = (reviewId, pullRequestNumber) =>
  api.post(`/github/analyze/${reviewId}/${pullRequestNumber}`);

export default api;
