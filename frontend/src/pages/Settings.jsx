
import { useEffect, useState } from "react";
import { Bell, Palette, Save, Settings as SettingsIcon } from "lucide-react";
import api from "../services/api";
import "./Settings.css";

function getApiError(err, fallback) {
  return (
    err.response?.data?.message ||
    err.response?.data?.error ||
    err.response?.data?.detail ||
    fallback
  );
}

export default function Settings({ theme, onThemeChange }) {
  const [settings, setSettings] = useState({
    themePreference: theme || "light",
    emailNotificationsEnabled: true,
    reviewNotificationsEnabled: true
  });

  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;

    api.get("/settings/me")
      .then(({ data }) => {
        if (!active) return;

        const savedTheme =
          data.themePreference === "dark" ? "dark" : "light";

        setSettings({
          themePreference: savedTheme,
          emailNotificationsEnabled:
            data.emailNotificationsEnabled ?? true,
          reviewNotificationsEnabled:
            data.reviewNotificationsEnabled ?? true
        });

        // Apply the saved theme to the entire application.
        onThemeChange?.(savedTheme);
      })
      .catch((err) => {
        if (active) {
          setError(getApiError(err, "Unable to load settings."));
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  function updateSetting(name, value) {
    setSettings(current => ({
      ...current,
      [name]: value
    }));

    if (name === "themePreference") {
      onThemeChange?.(value);
    }
  }

  async function saveSettings(event) {
    event.preventDefault();

    setMessage("");
    setError("");
    setSaving(true);

    try {
      const { data } = await api.put("/settings/me", settings);

      const savedTheme =
        data.themePreference === "dark" ? "dark" : "light";

      setSettings({
        themePreference: savedTheme,
        emailNotificationsEnabled:
          data.emailNotificationsEnabled ?? true,
        reviewNotificationsEnabled:
          data.reviewNotificationsEnabled ?? true
      });

      onThemeChange?.(savedTheme);

      setMessage("Your settings have been saved.");
    } catch (err) {
      setError(getApiError(err, "Unable to save settings."));
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return (
      <div className="settings-page">
        <div className="settings-panel">Loading settings...</div>
      </div>
    );
  }

  return (
    <main className="settings-page">
      <div className="settings-page-heading">
        <div>
          <span className="settings-eyebrow">PREFERENCES</span>
          <h2>Settings</h2>
          <p>Customize how CodeInsight works for you.</p>
        </div>

        <div className="settings-heading-icon">
          <SettingsIcon size={23} />
        </div>
      </div>

      {message && (
        <div className="settings-alert success" role="status">
          {message}
        </div>
      )}

      {error && (
        <div className="settings-alert error" role="alert">
          {error}
        </div>
      )}

      <form onSubmit={saveSettings}>
        <section className="settings-panel">
          <div className="settings-section-heading">
            <Palette size={19} />
            <div>
              <h3>Appearance</h3>
              <p>Choose the theme for your CodeInsight workspace.</p>
            </div>
          </div>

          <div className="settings-theme-options">
            <label
              className={`settings-theme-option ${
                settings.themePreference === "light" ? "selected" : ""
              }`}
            >
              <input
                type="radio"
                name="themePreference"
                value="light"
                checked={settings.themePreference === "light"}
                onChange={() => updateSetting("themePreference", "light")}
              />
              <span className="theme-preview light-preview">
                <i /><i /><i />
              </span>
              <strong>Light</strong>
            </label>

            <label
              className={`settings-theme-option ${
                settings.themePreference === "dark" ? "selected" : ""
              }`}
            >
              <input
                type="radio"
                name="themePreference"
                value="dark"
                checked={settings.themePreference === "dark"}
                onChange={() => updateSetting("themePreference", "dark")}
              />
              <span className="theme-preview dark-preview">
                <i /><i /><i />
              </span>
              <strong>Dark</strong>
            </label>
          </div>
        </section>

        <section className="settings-panel">
          <div className="settings-section-heading">
            <Bell size={19} />
            <div>
              <h3>Notifications</h3>
              <p>Choose which CodeInsight updates you want to receive.</p>
            </div>
          </div>

          <label className="settings-switch-row">
            <span>
              <strong>Email notifications</strong>
              <small>Receive account and product updates by email.</small>
            </span>

            <input
              type="checkbox"
              checked={settings.emailNotificationsEnabled}
              onChange={event =>
                updateSetting("emailNotificationsEnabled", event.target.checked)
              }
            />
          </label>

          <div className="settings-row-divider" />

          <label className="settings-switch-row">
            <span>
              <strong>Code review notifications</strong>
              <small>Receive updates when code reviews are completed.</small>
            </span>

            <input
              type="checkbox"
              checked={settings.reviewNotificationsEnabled}
              onChange={event =>
                updateSetting("reviewNotificationsEnabled", event.target.checked)
              }
            />
          </label>
        </section>

        <button
          className="settings-save-button"
          type="submit"
          disabled={saving}
        >
          <Save size={16} />
          {saving ? "Saving..." : "Save settings"}
        </button>
      </form>
    </main>
  );
}
