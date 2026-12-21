import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import axios from "axios";
import "./Login.css";
import { Eye, EyeOff } from "lucide-react";

const API_BASE_URL = "http://localhost:8080";

export default function Login() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ email: "", password: "" });
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  function handleChange(event) {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError("");

    if (!form.email.trim() || !form.password) {
      setError("Please enter your email and password.");
      return;
    }

    try {
      setLoading(true);

      const response = await axios.post(`${API_BASE_URL}/api/auth/login`, {
        email: form.email.trim(),
        password: form.password,
      });

      // The current CodeInsight backend returns the JWT in the "token" field.
      const token = response.data?.token ?? response.data?.accessToken;
      if (!token) {
        throw new Error(
          "Login succeeded, but the response did not contain a token. Check the backend AuthResponse."
        );
      }

      // Store the token for this browser session. Do not print or log it.
      sessionStorage.setItem("codelens_token", token);

      const user = response.data?.user;
      if (user) {
        sessionStorage.setItem("codelens_user", JSON.stringify(user));
      }

      // The dashboard route must exist in App.jsx.
      navigate("/", { replace: true });
    } catch (err) {
      const status = err.response?.status;
      if (status === 401 || status === 403) {
        setError("Incorrect email or password. Please try again.");
      } else if (err.response?.data?.message) {
        setError(err.response.data.message);
      } else if (err.message) {
        setError(err.message);
      } else {
        setError("Unable to connect to CodeInsight. Check that the backend is running.");
      }
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="login-page">
      <section className="login-shell" aria-label="CodeInsight login">
        <div className="login-brand-panel">
          <div className="login-brand">
            <span className="login-brand-mark" aria-hidden="true">C</span>
            <span>CodeInsight</span>
          </div>

          <div className="login-brand-copy">
            <p className="login-eyebrow">AI-POWERED CODE REVIEW</p>
            <h1>Write better code.<br />Ship with confidence.</h1>
            <p>
              Sign in to review Java code, understand findings, and track
              code quality from one workspace.
            </p>
          </div>

          <div className="login-brand-footer">
            <span className="login-status-dot" />
            Your code quality workspace
          </div>
        </div>

        <div className="login-form-panel">
          <div className="login-mobile-brand">
            <span className="login-brand-mark" aria-hidden="true">C</span>
            <span>CodeInsight</span>
          </div>

          <div className="login-heading">
            <p className="login-eyebrow">WELCOME BACK</p>
            <h2>Sign in to your account</h2>
            <p>Enter your account details to continue.</p>
          </div>

          <form className="login-form" onSubmit={handleSubmit}>
            <label htmlFor="login-email">Email address</label>
            <input
              id="login-email"
              name="email"
              type="email"
              autoComplete="email"
              placeholder="you@example.com"
              value={form.email}
              onChange={handleChange}
              required
            />

            <div className="login-password-label">
              <label htmlFor="login-password">Password</label>
            </div>
            <div className="login-password-wrap">
              <input
                id="login-password"
                name="password"
                type={showPassword ? "text" : "password"}
                autoComplete="current-password"
                placeholder="Enter your password"
                value={form.password}
                onChange={handleChange}
                required
              />
              <button
                className="login-show-password"
                type="button"
                onClick={() => setShowPassword((visible) => !visible)}
                aria-label={showPassword ? "Hide password" : "Show password"}
                title={showPassword ? "Hide password" : "Show password"}
              >
               {showPassword ? (
                <EyeOff size={19} />
               ) : (
                <Eye size={19} />
              )}
              </button>
            </div>

            {error && (
              <div className="login-error" role="alert">
                {error}
              </div>
            )}

            <button className="login-submit" type="submit" disabled={loading}>
              {loading ? "Signing in..." : "Sign in"}
              {!loading && <span aria-hidden="true">→</span>}
            </button>
          </form>

          <p className="login-register-note">
            Don’t have an account? <Link to="/register">Create an account</Link>
          </p>

          <p className="login-security-note">
            Protected access to your CodeInsight workspace.
          </p>
        </div>
      </section>
    </main>
  );
}
