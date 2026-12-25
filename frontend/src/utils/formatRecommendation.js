export function formatRecommendation(value) {
  if (!value) return "";

  let text = String(value)
    .replace(/```[\s\S]*?```/g, " ")
    .replace(/`([^`]+)`/g, "$1")
    .replace(/\*\*([^*]+)\*\*/g, "$1")
    .replace(/^[\s]*[-*]\s*/gm, "")
    .replace(/^[\s]*\d+[.)]\s*/gm, "")
    .replace(/\s+/g, " ")
    .trim();

  const recommendationMatch = text.match(
    /(?:Practical Recommendation to Fix|Recommendation)\s*:?\s*(.+)/i
  );

  if (recommendationMatch) {
    text = recommendationMatch[1];
  }

  text = text
    .replace(/\b(?:Example|Issue Explanation|Why is it a problem)\b.*$/i, "")
    .replace(/^\s*(?:To fix this issue,?\s*)?(?:I recommend\s*)?/i, "")
    .trim();

  if (text.length > 180) {
    const shortened = text.slice(0, 177);
    const lastSentence = shortened.lastIndexOf(".");
    text = (lastSentence > 60 ? shortened.slice(0, lastSentence + 1) : shortened.trim()) + "...";
  }

  return text;
}
