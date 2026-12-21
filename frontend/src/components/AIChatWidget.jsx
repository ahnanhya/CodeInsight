
import { useEffect, useRef, useState, useCallback } from "react";
import axios from "axios";
import {
  Bot,
  X,
  Send,
  Plus,
  MessageSquare,
  Trash2,
  Sparkles,
  LoaderCircle
} from "lucide-react";

import "./AIChatWidget.css";

const CHAT_API = "http://localhost:8080/api/chat";

function AIChatWidget() {
  const [isOpen, setIsOpen] = useState(false);
  const [conversations, setConversations] = useState([]);
  const [activeConversation, setActiveConversation] = useState(null);
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState("");
  const [loading, setLoading] = useState(false);
  const [historyOpen, setHistoryOpen] = useState(false);
  const [error, setError] = useState("");

  const messagesEndRef = useRef(null);

  // Load conversation history
  const loadConversations = useCallback(async () => {
    try {
      const response = await axios.get(
        `${CHAT_API}/conversations`
      );

      setConversations(response.data);
    } catch {
      setError("Could not load chat history.");
    }
  }, []);

  // Load conversations whenever chatbot opens
  useEffect(() => {
    if (isOpen) {
      // eslint-disable-next-line react-hooks/set-state-in-effect
      loadConversations();
    }
  }, [isOpen, loadConversations]);

  // Automatically scroll to the latest message
  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({
      behavior: "smooth"
    });
  }, [messages, loading]);

  // Create a new conversation
  const createConversation = async () => {
    try {
      setError("");

      const response = await axios.post(
        `${CHAT_API}/conversations`
      );

      const conversation = response.data;

      setActiveConversation(conversation);
      setMessages([]);

      setConversations((previous) => [
        conversation,
        ...previous
      ]);

      setHistoryOpen(false);

      return conversation;
    } catch {
      setError("Could not create a new conversation.");
      return null;
    }
  };

  // Open an existing conversation
  const openConversation = async (conversation) => {
    try {
      setError("");

      const response = await axios.get(
        `${CHAT_API}/conversations/${conversation.id}/messages`
      );

      setActiveConversation(conversation);
      setMessages(response.data);
      setHistoryOpen(false);
    } catch {
      setError("Could not load this conversation.");
    }
  };

  // Send a message and receive AI response
  const sendMessage = async (event) => {
    event.preventDefault();

    const text = input.trim();

    if (!text || loading) {
      return;
    }

    setError("");
    setInput("");

    let conversation = activeConversation;

    if (!conversation) {
      conversation = await createConversation();
    }

    if (!conversation) {
      setInput(text);
      return;
    }

    const temporaryMessage = {
      id: `temp-${Date.now()}`,
      role: "user",
      content: text
    };

    setMessages((previous) => [
      ...previous,
      temporaryMessage
    ]);

    setLoading(true);

    try {
      const response = await axios.post(
        `${CHAT_API}/conversations/${conversation.id}/messages`,
        {
          message: text
        }
      );

      setMessages((previous) => [
        ...previous,
        response.data
      ]);

      await loadConversations();

    } catch (err) {
      setError(
        err.response?.data?.detail ||
        err.response?.data?.message ||
        "Sorry, something went wrong. Please try again."
      );

      setInput(text);

    } finally {
      setLoading(false);
    }
  };

  // Delete a conversation
  const deleteConversation = async (conversationId) => {
    const confirmed = window.confirm(
      "Delete this conversation and its messages?"
    );

    if (!confirmed) {
      return;
    }

    try {
      await axios.delete(
        `${CHAT_API}/conversations/${conversationId}`
      );

      setConversations((previous) =>
        previous.filter(
          (item) => item.id !== conversationId
        )
      );

      if (activeConversation?.id === conversationId) {
        setActiveConversation(null);
        setMessages([]);
      }

      setError("");

    } catch {
      setError("Could not delete this conversation.");
    }
  };

  return (
    <>
      {/* Floating chatbot button */}
      {!isOpen && (
        <button
          className="ai-float-button"
          onClick={() => setIsOpen(true)}
          aria-label="Open CodeInsight AI Assistant"
          title="Chat with CodeInsight AI"
        >
          <Bot size={25} />

          <span className="ai-float-sparkle">
            <Sparkles size={13} />
          </span>
        </button>
      )}

      {/* Chat window */}
      {isOpen && (
        <section className="ai-chat-window">

          {/* Header */}
          <header className="ai-chat-header">

            <div className="ai-chat-brand">
              <div className="ai-chat-brand-icon">
                <Bot size={21} />
              </div>

              <div>
                <h3>CodeInsight AI</h3>

                <span>
                  <i className="ai-online-dot"></i>
                  AI Assistant
                </span>
              </div>
            </div>

            <div className="ai-chat-header-actions">

              <button
                onClick={createConversation}
                title="New conversation"
                aria-label="New conversation"
              >
                <Plus size={19} />
              </button>

              <button
                onClick={() =>
                  setHistoryOpen((previous) => !previous)
                }
                title="Chat history"
                aria-label="Chat history"
              >
                <MessageSquare size={18} />
              </button>

              <button
                onClick={() => setIsOpen(false)}
                title="Close chat"
                aria-label="Close chat"
              >
                <X size={20} />
              </button>

            </div>
          </header>

          {/* Chat history panel */}
          {historyOpen && (
            <div className="ai-history-panel">

              <div className="ai-history-heading">
                <strong>Chat history</strong>

                <button
                  onClick={() => setHistoryOpen(false)}
                >
                  <X size={16} />
                </button>
              </div>

              {conversations.length === 0 ? (
                <p className="ai-history-empty">
                  No previous conversations.
                </p>
              ) : (
                conversations.map((conversation) => (
                  <div
                    className={`ai-history-item ${
                      activeConversation?.id === conversation.id
                        ? "active"
                        : ""
                    }`}
                    key={conversation.id}
                  >

                    <button
                      className="ai-history-title"
                      onClick={() =>
                        openConversation(conversation)
                      }
                    >
                      <MessageSquare size={14} />

                      <span>
                        {conversation.title || "New Chat"}
                      </span>
                    </button>

                    <button
                      className="ai-history-delete"
                      onClick={() =>
                        deleteConversation(conversation.id)
                      }
                      title="Delete conversation"
                      aria-label="Delete conversation"
                    >
                      <Trash2 size={14} />
                    </button>

                  </div>
                ))
              )}

            </div>
          )}

          {/* Chat body */}
          <div className="ai-chat-body">

            {messages.length === 0 ? (

              <div className="ai-chat-welcome">

                <div className="ai-welcome-icon">
                  <Sparkles size={25} />
                </div>

                <h2>Hey! I'm CodeInsight AI.</h2>

                <p>
                  Ask me anything. I can help with programming,
                  Java, debugging, databases, technology and more.
                </p>

                <div className="ai-suggestion">
                  "Explain Java inheritance with an example."
                </div>

                <div className="ai-suggestion">
                  "How do I debug a NullPointerException?"
                </div>

              </div>

            ) : (

              <div className="ai-message-list">

                {messages.map((message) => (
                  <div
                    className={`ai-message ${
                      message.role === "user"
                        ? "user"
                        : "assistant"
                    }`}
                    key={message.id}
                  >

                    {message.role === "assistant" && (
                      <div className="ai-message-avatar">
                        <Bot size={15} />
                      </div>
                    )}

                    <div className="ai-message-content">
                      {message.content}
                    </div>

                  </div>
                ))}

                {loading && (
                  <div className="ai-message assistant">

                    <div className="ai-message-avatar">
                      <Bot size={15} />
                    </div>

                    <div className="ai-typing">
                      <LoaderCircle
                        size={16}
                        className="ai-spinner"
                      />
                      Thinking...
                    </div>

                  </div>
                )}

                <div ref={messagesEndRef} />

              </div>

            )}

          </div>

          {/* Error message */}
          {error && (
            <div className="ai-chat-error">
              {error}
            </div>
          )}

          {/* Message input */}
          <form
            className="ai-chat-input-area"
            onSubmit={sendMessage}
          >

            <textarea
              value={input}
              onChange={(event) =>
                setInput(event.target.value)
              }
              placeholder="Ask CodeInsight AI anything..."
              rows={1}
              disabled={loading}
              onKeyDown={(event) => {
                if (
                  event.key === "Enter" &&
                  !event.shiftKey
                ) {
                  event.preventDefault();
                  sendMessage(event);
                }
              }}
            />

            <button
              type="submit"
              disabled={!input.trim() || loading}
              aria-label="Send message"
              title="Send message"
            >
              <Send size={17} />
            </button>

          </form>

          {/* Footer */}
          <footer className="ai-chat-footer">
            Powered by Ollama · Your chat history is saved
          </footer>

        </section>
      )}
    </>
  );
}

export default AIChatWidget;
