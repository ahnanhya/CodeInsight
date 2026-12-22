
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { UserRound, Save, LockKeyhole, Github } from "lucide-react";
import api from "../services/api";
import "./Account.css";

function getApiError(err, fallback) {
  return (
    err.response?.data?.message ||
    err.response?.data?.error ||
    err.response?.data?.detail ||
    fallback
  );
}

export default function Account() {
  const navigate = useNavigate();

  const [profile, setProfile] = useState({
    username: "",
    email: "",
    githubUsername: "",
    createdAt: ""
  });

  const [passwords, setPasswords] = useState({
    currentPassword: "",
    newPassword: "",
    confirmPassword: ""
  });

  const [loading, setLoading] = useState(true);
  const [savingProfile, setSavingProfile] = useState(false);
  const [savingPassword, setSavingPassword] = useState(false);

  const [profileMessage, setProfileMessage] = useState("");
  const [profileError, setProfileError] = useState("");
  const [passwordMessage, setPasswordMessage] = useState("");
  const [passwordError, setPasswordError] = useState("");

  useEffect(() => {
    let active = true;

    api.get("/account/me")
      .then(({ data }) => {
        if (active) {
          setProfile({
            username: data.username || "",
            email: data.email || "",
            githubUsername: data.githubUsername || "",
            createdAt: data.createdAt || ""
          });
        }
      })
      .catch((err) => {
        if (active) {
          setProfileError(
            getApiError(err, "Unable to load account details.")
          );
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  function changeProfileField(event) {
    setProfile(current => ({
      ...current,
      [event.target.name]: event.target.value
    }));
  }

  function changePasswordField(event) {
    setPasswords(current => ({
      ...current,
      [event.target.name]: event.target.value
    }));
  }

  async function saveProfile(event) {
    event.preventDefault();

    setProfileMessage("");
    setProfileError("");
    setSavingProfile(true);

    try {
      const previousEmail = profile.email.trim().toLowerCase();

      const { data } = await api.put("/account/profile", {
        username: profile.username.trim(),
        email: profile.email.trim(),
        githubUsername: profile.githubUsername.trim()
      });

      setProfile(current => ({
        ...current,
        username: data.username || "",
        email: data.email || "",
        githubUsername: data.githubUsername || ""
      }));

      const storedUser = JSON.parse(
        sessionStorage.getItem("codelens_user") || "{}"
      );

      sessionStorage.setItem(
        "codelens_user",
        JSON.stringify({ ...storedUser, ...data })
      );

      if (data.email.toLowerCase() !== previousEmail) {
        sessionStorage.removeItem("codelens_token");

        setProfileMessage(
          "Email updated. Please sign in again with your new email address."
        );

        setTimeout(() => navigate("/login", { replace: true }), 1200);
      } else {
        setProfileMessage("Your account details have been updated.");
      }
    } catch (err) {
      setProfileError(
        getApiError(err, "Unable to update account details.")
      );
    } finally {
      setSavingProfile(false);
    }
  }

  async function changePassword(event) {
    event.preventDefault();

    setPasswordMessage("");
    setPasswordError("");

    if (passwords.newPassword !== passwords.confirmPassword) {
      setPasswordError("The new passwords do not match.");
      return;
    }

    if (passwords.newPassword.length < 8) {
      setPasswordError(
        "Your new password must contain at least 8 characters."
      );
      return;
    }

    setSavingPassword(true);

    try {
      const { data } = await api.put("/account/password", {
        currentPassword: passwords.currentPassword,
        newPassword: passwords.newPassword
      });

      setPasswords({
        currentPassword: "",
        newPassword: "",
        confirmPassword: ""
      });

      setPasswordMessage(
        data.message || "Password changed successfully."
      );
    } catch (err) {
      setPasswordError(
        getApiError(err, "Unable to change password.")
      );
    } finally {
      setSavingPassword(false);
    }
  }

  if (loading) {
    return (
      <div className="account-page">
        <div className="account-panel">
          Loading account details...
        </div>
      </div>
    );
  }

  return (
    <main className="account-page">
      <div className="account-page-heading">
        <div>
          <span className="account-eyebrow">PROFILE</span>
          <h2>Account</h2>
          <p>Manage your personal information and password.</p>
        </div>

        <div className="account-heading-icon">
          <UserRound size={23} />
        </div>
      </div>

      <section className="account-panel">
        <div className="account-section-heading">
          <div>
            <h3>Personal information</h3>
            <p>
              Update the details associated with your CodeInsight account.
            </p>
          </div>
        </div>

        {profileMessage && (
          <div className="account-alert success" role="status">
            {profileMessage}
          </div>
        )}

        {profileError && (
          <div className="account-alert error" role="alert">
            {profileError}
          </div>
        )}

        <form className="account-form" onSubmit={saveProfile}>
          <label htmlFor="account-username">Username</label>
          <input
            id="account-username"
            name="username"
            value={profile.username}
            onChange={changeProfileField}
            minLength={3}
            maxLength={50}
            required
          />

          <label htmlFor="account-email">Email address</label>
          <input
            id="account-email"
            name="email"
            type="email"
            value={profile.email}
            onChange={changeProfileField}
            maxLength={150}
            required
          />

          <label htmlFor="account-github">
            <Github size={16} />
            GitHub username
          </label>

          <input
            id="account-github"
            name="githubUsername"
            type="text"
            value={profile.githubUsername}
            onChange={changeProfileField}
            maxLength={100}
            placeholder="Enter your GitHub username"
          />

          <p className="account-muted">
            Enter your GitHub username without the @ symbol.
          </p>

          {profile.createdAt && (
            <p className="account-muted">
              Member since{" "}
              {new Date(profile.createdAt).toLocaleDateString()}
            </p>
          )}

          <button
            className="account-primary-button"
            type="submit"
            disabled={savingProfile}
          >
            <Save size={16} />
            {savingProfile ? "Saving..." : "Save changes"}
          </button>
        </form>
      </section>

      <section className="account-panel">
        <div className="account-section-heading">
          <div className="account-section-icon">
            <LockKeyhole size={19} />
          </div>

          <div>
            <h3>Change password</h3>
            <p>Use your current password to set a new one.</p>
          </div>
        </div>

        {passwordMessage && (
          <div className="account-alert success" role="status">
            {passwordMessage}
          </div>
        )}

        {passwordError && (
          <div className="account-alert error" role="alert">
            {passwordError}
          </div>
        )}

        <form className="account-form" onSubmit={changePassword}>
          <label htmlFor="current-password">
            Current password
          </label>

          <input
            id="current-password"
            name="currentPassword"
            type="password"
            autoComplete="current-password"
            value={passwords.currentPassword}
            onChange={changePasswordField}
            required
          />

          <label htmlFor="new-password">New password</label>

          <input
            id="new-password"
            name="newPassword"
            type="password"
            autoComplete="new-password"
            minLength={8}
            value={passwords.newPassword}
            onChange={changePasswordField}
            required
          />

          <label htmlFor="confirm-new-password">
            Confirm new password
          </label>

          <input
            id="confirm-new-password"
            name="confirmPassword"
            type="password"
            autoComplete="new-password"
            minLength={8}
            value={passwords.confirmPassword}
            onChange={changePasswordField}
            required
          />

          <button
            className="account-primary-button"
            type="submit"
            disabled={savingPassword}
          >
            <LockKeyhole size={16} />
            {savingPassword ? "Updating..." : "Update password"}
          </button>
        </form>
      </section>
    </main>
  );
}
