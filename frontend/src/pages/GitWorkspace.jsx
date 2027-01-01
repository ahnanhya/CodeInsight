import { useEffect, useMemo, useState } from "react";
import { GitBranch, GitCommitHorizontal, GitPullRequestArrow, RefreshCw, FolderGit2, Plus, Trash2, ShieldCheck } from "lucide-react";
import api, { getGitBranches, getGitTree, getGitFile, commitGitFiles, createGitBranch, deleteGitBranch } from "../services/api";
import "./GitWorkspace.css";

const messageOf = (error) => error.response?.data?.message || error.response?.data?.error || error.message || "GitHub operation failed.";

export default function GitWorkspace() {
  const [repositories, setRepositories] = useState([]);
  const [repositoryId, setRepositoryId] = useState("");
  const [branches, setBranches] = useState([]);
  const [branch, setBranch] = useState("");
  const [files, setFiles] = useState([]);
  const [selectedPath, setSelectedPath] = useState("");
  const [content, setContent] = useState("");
  const [originalContent, setOriginalContent] = useState("");
  const [commitMessage, setCommitMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const [loadingFile, setLoadingFile] = useState(false);
  const [notice, setNotice] = useState("");
  const [error, setError] = useState("");
  const [newBranchName, setNewBranchName] = useState("");
  const [showBranchCreate, setShowBranchCreate] = useState(false);

  const selectedRepo = repositories.find((repo) => String(repo.id) === String(repositoryId));
  const changed = content !== originalContent && Boolean(selectedPath);
  const supportedFiles = useMemo(() => files.filter((file) => file.type === "blob" && !file.path.startsWith(".git/")), [files]);

  useEffect(() => {
    api.get("/repositories").then(({ data }) => {
      const list = Array.isArray(data) ? data : [];
      setRepositories(list);
      if (list.length) changeRepository(String(list[0].id), list);
    }).catch((err) => setError(messageOf(err)));
  }, []);


  async function pullLatest(id = repositoryId, branchName = branch) {
    if (!id || !branchName) return;
    setBusy(true); setError(""); setNotice("");
    try {
      const { data } = await getGitTree(id, branchName);
      const entries = (data.tree || []).filter((item) => item.type === "blob" && !item.path.startsWith(".git/") && !item.path.includes("/node_modules/"));
      setFiles(entries);
      if (selectedPath && !entries.some((item) => item.path === selectedPath)) {
        setSelectedPath(""); setContent(""); setOriginalContent("");
      }
      setNotice(`Pulled latest repository tree from ${branchName}. Select a file to load its contents.`);
    } catch (err) { setError(messageOf(err)); }
    finally { setBusy(false); }
  }

  async function openFile(path) {
    setSelectedPath(path); setLoadingFile(true); setError(""); setNotice("");
    try {
      const { data } = await getGitFile(repositoryId, branch, path);
      setContent(data.content); setOriginalContent(data.content);
    } catch (err) { setError(messageOf(err)); }
    finally { setLoadingFile(false); }
  }

  async function handleCommit(event) {
    event.preventDefault();
    if (!changed) { setError("There are no changes to commit."); return; }
    if (!commitMessage.trim()) { setError("Enter a commit message."); return; }
    setBusy(true); setError(""); setNotice("");
    try {
      const { data } = await commitGitFiles(repositoryId, { branch, message: commitMessage.trim(), files: { [selectedPath]: content } });
      setOriginalContent(content); setCommitMessage("");
      const analysisNotice = `${data.message} Commit: ${data.commitSha?.slice(0, 7)}. ${data.analysisStatus === "COMPLETED" ? `Post-push analysis completed: ${data.analysisFindingCount} findings, quality score ${data.analysisQualityScore}.` : data.analysisMessage || "Post-push analysis did not complete."}`;
      await pullLatest(repositoryId, branch);
      setNotice(analysisNotice);
    } catch (err) { setError(messageOf(err)); }
    finally { setBusy(false); }
  }


  async function handleCreateBranch(event) {
    event.preventDefault();
    const name = newBranchName.trim();
    if (!name || !branch) return;
    setBusy(true); setError(""); setNotice("");
    try {
      const { data } = await createGitBranch(repositoryId, { name, sourceBranch: branch });
      const refreshed = await getGitBranches(repositoryId);
      setBranches(refreshed.data || []); setNewBranchName(""); setShowBranchCreate(false);
      setNotice(`${data.message} ${name} is ready. Select it from the branch list to work on it.`);
    } catch (err) { setError(messageOf(err)); }
    finally { setBusy(false); }
  }

  async function handleDeleteBranch() {
    if (!branch || !selectedRepo || branch === selectedRepo.defaultBranch) return;
    if (!window.confirm(`Delete branch ${branch} from GitHub? This cannot be undone from CodeInsight.`)) return;
    setBusy(true); setError(""); setNotice("");
    try {
      const { data } = await deleteGitBranch(repositoryId, branch);
      const refreshed = await getGitBranches(repositoryId);
      setBranches(refreshed.data || []);
      const fallback = refreshed.data?.find((item) => item.name === selectedRepo.defaultBranch)?.name || refreshed.data?.[0]?.name || "";
      setBranch(fallback); setSelectedPath(""); setContent(""); setOriginalContent("");
      if (fallback) await pullLatest(repositoryId, fallback);
      setNotice(data.message);
    } catch (err) { setError(messageOf(err)); }
    finally { setBusy(false); }
  }

  async function changeRepository(id, repositoryList = repositories) {
    setRepositoryId(id); setBranch(""); setBranches([]); setFiles([]); setSelectedPath(""); setContent(""); setOriginalContent("");
    if (!id) return;
    setBusy(true); setError(""); setNotice("");
    try {
      const { data } = await getGitBranches(id);
      setBranches(data || []);
      const repo = repositoryList.find((item) => String(item.id) === String(id));
      const next = data?.find((item) => item.name === repo?.defaultBranch)?.name || data?.[0]?.name || "";
      setBranch(next);
      if (next) {
        const tree = await getGitTree(id, next);
        setFiles((tree.data.tree || []).filter((item) => item.type === "blob"));
        setNotice(`Pulled latest repository tree from ${next}.`);
      }
    } catch (err) { setError(messageOf(err)); }
    finally { setBusy(false); }
  }

  async function changeBranch(next) {
    setBranch(next); setSelectedPath(""); setContent(""); setOriginalContent("");
    await pullLatest(repositoryId, next);
  }

  return <main className="git-workspace">
    <header className="git-workspace-heading"><div><p className="git-eyebrow">GITHUB WORKSPACE</p><h1>Git Operations</h1><p>Pull the latest files, edit a file, then commit and push your change to GitHub.</p></div>
      <button className="git-secondary" onClick={() => pullLatest()} disabled={!repositoryId || !branch || busy}><RefreshCw size={16}/> Pull latest</button>
    </header>
    <section className="git-toolbar">
      <label>Repository<select value={repositoryId} onChange={(e) => changeRepository(e.target.value)}><option value="">Choose connected repository</option>{repositories.map((repo) => <option key={repo.id} value={repo.id}>{repo.fullName}</option>)}</select></label>
      <label><span><GitBranch size={14}/> Branch</span><select value={branch} onChange={(e) => changeBranch(e.target.value)} disabled={!branches.length}><option value="">Choose branch</option>{branches.map((item) => <option key={item.name} value={item.name}>{item.name}</option>)}</select></label>
      <div className="git-branch-actions"><button type="button" className="git-secondary" onClick={() => setShowBranchCreate((value) => !value)} disabled={!repositoryId || busy}><Plus size={15}/> New branch</button><button type="button" className="git-secondary git-delete-branch" onClick={handleDeleteBranch} disabled={!branch || !selectedRepo || branch === selectedRepo.defaultBranch || busy}><Trash2 size={15}/> Delete branch</button></div>
      <div className="git-branch-status"><FolderGit2 size={17}/><span>{supportedFiles.length} files in branch</span></div>
    </section>
    {showBranchCreate && <form className="git-create-branch" onSubmit={handleCreateBranch}><label>New branch name<input value={newBranchName} onChange={(e) => setNewBranchName(e.target.value)} placeholder="feature/branch-name" maxLength={150}/></label><span>Branch from: <strong>{branch}</strong></span><button type="submit" disabled={!newBranchName.trim() || busy}><Plus size={15}/> Create branch</button></form>}
    {error && <p className="git-alert error">{error}</p>}{notice && <p className="git-alert success"><ShieldCheck size={15}/> {notice}</p>}
    {!repositories.length && <section className="git-empty">Connect a GitHub repository in the Repositories page before using Git Operations.</section>}
    <section className="git-editor-layout">
      <aside className="git-file-panel"><h2>Repository files</h2>{busy && !files.length ? <p>Loading…</p> : supportedFiles.length ? <div className="git-file-list">{supportedFiles.map((file) => <button key={file.path} className={selectedPath === file.path ? "selected" : ""} onClick={() => openFile(file.path)}>{file.path}</button>)}</div> : <p className="git-muted">Pull a branch to view its files.</p>}</aside>
      <section className="git-editor-panel"><div className="git-editor-top"><strong>{selectedPath || "Select a file"}</strong><span>{loadingFile ? "Loading file…" : changed ? "Modified" : selectedPath ? "No local changes" : "Read and edit files"}</span></div>
        <textarea spellCheck="false" value={content} onChange={(e) => setContent(e.target.value)} disabled={!selectedPath || loadingFile} placeholder="Choose a file from the repository list to view and edit it." />
        <form className="git-commit-form" onSubmit={handleCommit}><label>Commit message<input value={commitMessage} onChange={(e) => setCommitMessage(e.target.value)} placeholder="Describe your change" maxLength={200}/></label><button type="submit" disabled={!changed || !commitMessage.trim() || busy}><GitCommitHorizontal size={16}/>{busy ? "Publishing…" : "Commit & Push"}</button></form>
        <p className="git-muted git-footnote"><GitPullRequestArrow size={14}/> Commit & Push creates a GitHub commit on the selected branch. It requires a token with Contents: read and write permission.</p>
      </section>
    </section>
  </main>;
}
