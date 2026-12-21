const severityRank = {
  HIGH: 3,
  MEDIUM: 2,
  LOW: 1,
};

function normalizedText(value) {
  return String(value ?? "").trim().replace(/\s+/g, " ").toLowerCase();
}

export function groupFindings(findings) {
  const groups = new Map();

  for (const [index, finding] of findings.entries()) {
    const review = finding.codeReview || {};
    const repositoryName = review.repositoryName?.trim() || "";
    const fileName = String(finding.fileName || "").replaceAll("\\", "/").trim();
    const issueType = normalizedText(finding.issueType);
    const language = normalizedText(finding.language || "unknown");
    const description = normalizedText(finding.description);
    const scope = repositoryName
      ? repositoryName.toLowerCase()
      : review.id != null
        ? `review:${review.id}`
        : `finding:${finding.id}`;
    const key = issueType && fileName && description
      ? JSON.stringify([scope, language, issueType, fileName, description])
      : `finding:${finding.id ?? index}`;

    let group = groups.get(key);
    if (!group) {
      group = {
        ...finding,
        groupKey: key,
        repositoryName,
        occurrenceCount: 0,
        lineNumbers: new Set(),
        pullRequestNumbers: new Set(),
      };
      groups.set(key, group);
    }

    group.occurrenceCount += 1;

    if (finding.lineNumber != null) {
      group.lineNumbers.add(finding.lineNumber);
    }

    if (review.pullRequestNumber != null) {
      group.pullRequestNumbers.add(review.pullRequestNumber);
    }

    const currentRank = severityRank[String(group.severity || "").toUpperCase()] || 0;
    const newRank = severityRank[String(finding.severity || "").toUpperCase()] || 0;
    if (newRank > currentRank) {
      group.severity = finding.severity;
    }

    if (!group.aiRecommendation && finding.aiRecommendation) {
      group.aiRecommendation = finding.aiRecommendation;
    }
  }

  return [...groups.values()]
    .map((group) => ({
      ...group,
      lineNumbers: [...group.lineNumbers].sort((left, right) => left - right),
      pullRequestNumbers: [...group.pullRequestNumbers].sort((left, right) => left - right),
    }))
    .sort((left, right) => {
      const severityDifference =
        (severityRank[String(right.severity || "").toUpperCase()] || 0) -
        (severityRank[String(left.severity || "").toUpperCase()] || 0);

      return severityDifference ||
        left.repositoryName.localeCompare(right.repositoryName) ||
        String(left.fileName || "").localeCompare(String(right.fileName || "")) ||
        String(left.issueType || "").localeCompare(String(right.issueType || ""));
    });
}
