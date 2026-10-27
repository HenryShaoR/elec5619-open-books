import React, { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import {
  MessageSquare,
  X,
  Send,
  Sparkles,
  RotateCcw,
  BookOpen,
  ArrowRight,
  Loader2,
  Bot,
  User,
} from "lucide-react";
import { useAuth } from "../hooks/useAuth";
import {
  sendChatMessage,
  type ChatMessage,
  type AiFunctionCall,
  type BookToolResult,
} from "../api/chat";

interface DisplayTurn {
  id: string;
  role: "user" | "assistant";
  content: string;
  functionCalls?: AiFunctionCall[];
}

const INITIAL_GREETING: DisplayTurn = {
  id: "initial-greeting",
  role: "assistant",
  content:
    "Hello! I'm OpenBook Assistant. Tell me what kind of books, genres, or themes you're in the mood for, and I'll find recommendations for you!",
};

export function ChatbotWidget() {
  const { user } = useAuth();
  const [isOpen, setIsOpen] = useState(false);
  const [input, setInput] = useState("");
  const [isLoading, setIsLoading] = useState(false);
  const [turns, setTurns] = useState<DisplayTurn[]>([INITIAL_GREETING]);
  const messagesEndRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);

  // Auto-scroll when turns change or window opens
  useEffect(() => {
    if (isOpen) {
      messagesEndRef.current?.scrollIntoView({ behavior: "smooth" });
    }
  }, [turns, isOpen, isLoading]);

  // Focus input on open
  useEffect(() => {
    if (isOpen && user) {
      setTimeout(() => inputRef.current?.focus(), 150);
    }
  }, [isOpen, user]);

  const handleResetConversation = () => {
    setTurns([INITIAL_GREETING]);
    setInput("");
  };

  const handleSend = async (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    const trimmed = input.trim();
    if (!trimmed || isLoading) return;

    const userTurn: DisplayTurn = {
      id: `user-${Date.now()}`,
      role: "user",
      content: trimmed,
    };

    const nextTurns = [...turns, userTurn];
    setTurns(nextTurns);
    setInput("");
    setIsLoading(true);

    try {
      // Build conversation history payload (excluding the greeting if preferred, or sending all)
      const apiMessages: ChatMessage[] = nextTurns
        .filter((t) => t.id !== "initial-greeting" || t.role === "user")
        .map((t) => ({
          role: t.role,
          content: t.content,
        }));

      // If the conversation is just starting, include user's first prompt
      if (apiMessages.length === 0) {
        apiMessages.push({ role: "user", content: trimmed });
      }

      const response = await sendChatMessage(apiMessages);

      const assistantTurn: DisplayTurn = {
        id: `assistant-${Date.now()}`,
        role: "assistant",
        content:
          response.reply ||
          "Here are the books I found for you in our catalogue:",
        functionCalls: response.functionCalls,
      };

      setTurns((prev) => [...prev, assistantTurn]);
    } catch (err: unknown) {
      const errorMessage =
        err instanceof Error ? err.message : "Failed to get a response.";
      setTurns((prev) => [
        ...prev,
        {
          id: `error-${Date.now()}`,
          role: "assistant",
          content: `Sorry, I encountered an issue: ${errorMessage}. Please try again in a moment.`,
        },
      ]);
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <>
      {/* Floating Toggle Button */}
      {!isOpen && (
        <button
          type="button"
          onClick={() => setIsOpen(true)}
          className="fixed bottom-6 right-6 z-50 flex h-14 w-14 items-center justify-center rounded-full bg-openbook-700 text-white shadow-xl transition-all duration-300 hover:scale-105 hover:bg-openbook-800 hover:shadow-2xl focus:outline-none active:scale-95 group"
          aria-label="Open AI Book Assistant"
        >
          <Sparkles className="h-6 w-6 text-gold-400 transition-transform duration-300 group-hover:rotate-12" />
          <span className="sr-only">Open Chat</span>
        </button>
      )}

      {/* Chat Window */}
      {isOpen && (
        <div
          role="dialog"
          aria-label="AI Chat Assistant"
          className="fixed bottom-6 right-6 z-50 flex h-[560px] max-h-[85vh] w-[92vw] max-w-[420px] flex-col overflow-hidden rounded-2xl border border-openbook-line bg-paper-50 shadow-2xl animate-in fade-in slide-in-from-bottom-4 duration-200"
        >
          {/* Header */}
          <div className="flex items-center justify-between border-b border-openbook-line bg-gradient-to-r from-openbook-900 to-openbook-800 px-4 py-3 text-white">
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-full bg-openbook-700/80 border border-gold-400/40">
                <Sparkles className="h-4.5 w-4.5 text-gold-400" />
              </div>
              <div>
                <h3 className="text-sm font-semibold leading-tight flex items-center gap-1.5">
                  OpenBook Assistant
                  <span className="inline-block h-2 w-2 rounded-full bg-emerald-400"></span>
                </h3>
                <p className="text-[11px] text-white/70">
                  AI Catalogue Guide & Recommendation
                </p>
              </div>
            </div>

            <div className="flex items-center gap-1">
              <button
                type="button"
                onClick={handleResetConversation}
                className="flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-white/75 transition hover:bg-white/10 hover:text-white"
                title="Restart conversation"
                aria-label="Restart conversation"
              >
                <RotateCcw className="h-4 w-4" />
              </button>
              <button
                type="button"
                onClick={() => setIsOpen(false)}
                className="flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-white/75 transition hover:bg-white/10 hover:text-white"
                title="Close chat"
                aria-label="Close chat"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
          </div>

          {/* Messages Body */}
          <div className="flex-1 overflow-y-auto p-4 space-y-4 text-sm">
            {turns.map((turn) => (
              <div
                key={turn.id}
                className={`flex gap-2.5 ${
                  turn.role === "user" ? "justify-end" : "justify-start"
                }`}
              >
                {turn.role === "assistant" && (
                  <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-openbook-100 text-openbook-800 border border-openbook-200 mt-0.5">
                    <Bot className="h-4 w-4" />
                  </div>
                )}

                <div
                  className={`max-w-[82%] space-y-2.5 ${
                    turn.role === "user"
                      ? "rounded-2xl rounded-tr-xs bg-openbook-700 px-4 py-2.5 text-white shadow-xs"
                      : "rounded-2xl rounded-tl-xs bg-white border border-openbook-line px-4 py-2.5 text-openbook-950 shadow-xs"
                  }`}
                >
                  <p className="whitespace-pre-wrap leading-relaxed">
                    {turn.content}
                  </p>

                  {/* Render Book Cards if present */}
                  {turn.functionCalls && turn.functionCalls.length > 0 && (
                    <div className="mt-2 space-y-2 border-t border-openbook-line/60 pt-2">
                      {turn.functionCalls.map((call, idx) => {
                        if (call.name === "display_book_cards") {
                          const books = (call.parameters ||
                            []) as BookToolResult[];
                          if (!Array.isArray(books) || books.length === 0)
                            return null;

                          return (
                            <div key={idx} className="space-y-2">
                              <span className="text-[11px] font-semibold text-openbook-700 tracking-wider uppercase">
                                Recommended Books ({books.length})
                              </span>
                              <div className="grid grid-cols-1 gap-2">
                                {books.map((book) => (
                                  <Link
                                    key={book.id}
                                    to={`/gallery/view/${book.id}`}
                                    onClick={() => setIsOpen(false)}
                                    className="group flex gap-3 rounded-xl border border-openbook-line bg-paper-50 p-2.5 transition-all hover:border-openbook-500 hover:bg-white hover:shadow-md"
                                  >
                                    {/* Thumbnail */}
                                    <div className="h-16 w-12 shrink-0 overflow-hidden rounded-md bg-paper-200 shadow-xs">
                                      {book.coverImage ? (
                                        <img
                                          src={book.coverImage}
                                          alt={book.title}
                                          className="h-full w-full object-cover transition-transform group-hover:scale-105"
                                        />
                                      ) : (
                                        <div className="flex h-full w-full items-center justify-center bg-openbook-900 text-gold-400">
                                          <BookOpen className="h-5 w-5" />
                                        </div>
                                      )}
                                    </div>

                                    {/* Details */}
                                    <div className="min-w-0 flex-1 flex flex-col justify-center">
                                      <h4 className="truncate text-xs font-semibold text-openbook-950 group-hover:text-openbook-700">
                                        {book.title}
                                      </h4>
                                      <p className="truncate text-[11px] text-black/60">
                                        {book.authors?.join(", ") || "Unknown Author"}
                                      </p>

                                      {/* Tags */}
                                      {book.tags && book.tags.length > 0 && (
                                        <div className="mt-1 flex flex-wrap gap-1">
                                          {book.tags.slice(0, 2).map((t) => (
                                            <span
                                              key={t}
                                              className="rounded-full bg-openbook-100 px-1.5 py-0.5 text-[9px] font-medium text-openbook-800"
                                            >
                                              {t.replace(/_/g, " ")}
                                            </span>
                                          ))}
                                          {book.tags.length > 2 && (
                                            <span className="text-[9px] text-black/40">
                                              +{book.tags.length - 2}
                                            </span>
                                          )}
                                        </div>
                                      )}
                                    </div>

                                    {/* Action Arrow */}
                                    <div className="flex items-center text-openbook-600 transition-transform group-hover:translate-x-0.5">
                                      <ArrowRight className="h-4 w-4" />
                                    </div>
                                  </Link>
                                ))}
                              </div>
                            </div>
                          );
                        }
                        return null;
                      })}
                    </div>
                  )}
                </div>

                {turn.role === "user" && (
                  <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-openbook-700 text-white mt-0.5">
                    <User className="h-4 w-4" />
                  </div>
                )}
              </div>
            ))}

            {/* Typing Indicator */}
            {isLoading && (
              <div className="flex items-center gap-2.5 text-openbook-800">
                <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-openbook-100 text-openbook-800 border border-openbook-200">
                  <Bot className="h-4 w-4" />
                </div>
                <div className="flex items-center gap-2 rounded-2xl rounded-tl-xs bg-white border border-openbook-line px-3.5 py-2 text-xs text-openbook-700 shadow-xs">
                  <Loader2 className="h-3.5 w-3.5 animate-spin text-openbook-600" />
                  <span>Searching catalogue & formulating answer...</span>
                </div>
              </div>
            )}

            <div ref={messagesEndRef} />
          </div>

          {/* Bottom Bar: Input or Auth Prompt */}
          <div className="border-t border-openbook-line bg-white p-3">
            {user ? (
              <form onSubmit={handleSend} className="flex items-center gap-2">
                <input
                  ref={inputRef}
                  type="text"
                  value={input}
                  onChange={(e) => setInput(e.target.value)}
                  placeholder="Describe a book or genre you'd like..."
                  disabled={isLoading}
                  className="flex-1 rounded-xl border border-openbook-line bg-paper-50 px-3.5 py-2 text-sm text-openbook-950 placeholder:text-black/40 focus:border-openbook-600 focus:bg-white focus:outline-none"
                />
                <button
                  type="submit"
                  disabled={isLoading || !input.trim()}
                  className="btn btn-primary flex h-9 w-9 shrink-0 items-center justify-center rounded-xl p-0 transition-transform active:scale-95 disabled:opacity-40"
                  aria-label="Send message"
                >
                  <Send className="h-4 w-4" />
                </button>
              </form>
            ) : (
              <div className="flex items-center justify-between gap-2 px-1 py-0.5">
                <span className="text-xs text-black/60">
                  Sign in to chat with OpenBook Assistant
                </span>
                <Link
                  to="/signin"
                  onClick={() => setIsOpen(false)}
                  className="btn btn-primary px-3 py-1.5 text-xs font-semibold"
                >
                  Sign In
                </Link>
              </div>
            )}
          </div>
        </div>
      )}
    </>
  );
}

