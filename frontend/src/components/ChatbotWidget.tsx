import React, { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import {
  X,
  Send,
  Sparkles,
  RotateCcw,
  Loader2,
} from "lucide-react";
import { useAuth } from "../hooks/useAuth";
import type { Ticket } from "../api/tickets";
import {
  sendChatMessage,
  type ChatMessage,
  type AiFunctionCall,
  type BookToolResult,
  type TicketProposal,
  type OrderSummary,
} from "../api/chat";
import { ChatBookCard } from "./chat/ChatBookCard";
import { ChatTicketCard } from "./chat/ChatTicketCard";
import { ChatOrderCard } from "./chat/ChatOrderCard";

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
    "Hello! I'm OpenBook Assistant. I can recommend books from our catalogue, help you raise returns, refunds, or general support tickets, and check the status of your existing tickets!",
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

  const sendUserMessage = async (messageText: string) => {
    const trimmed = messageText.trim();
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
      const apiMessages: ChatMessage[] = nextTurns
        .filter((t) => t.id !== "initial-greeting" || t.role === "user")
        .map((t) => ({
          role: t.role,
          content: t.content,
        }));

      if (apiMessages.length === 0) {
        apiMessages.push({ role: "user", content: trimmed });
      }

      const response = await sendChatMessage(apiMessages);

      const assistantTurn: DisplayTurn = {
        id: `assistant-${Date.now()}`,
        role: "assistant",
        content: response.reply || "",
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

  const handleSend = async (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    await sendUserMessage(input);
  };

  return (
    <>
      {/* Floating Toggle Button */}
      {!isOpen && (
        <button
          type="button"
          onClick={() => setIsOpen(true)}
          className="fixed bottom-6 right-6 z-50 flex h-14 w-14 items-center justify-center rounded-full bg-openbook-700 text-white shadow-xl transition-all duration-300 hover:scale-105 hover:bg-openbook-800 hover:shadow-2xl focus:outline-none active:scale-95 group"
          aria-label="Open AI Assistant"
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
          className="fixed bottom-6 right-6 z-50 flex h-[580px] max-h-[85vh] w-[92vw] max-w-[440px] flex-col overflow-hidden rounded-2xl border border-openbook-line bg-paper-50 shadow-2xl animate-in fade-in slide-in-from-bottom-4 duration-200"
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
                </h3>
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
          <div className="flex-1 overflow-y-auto overflow-x-hidden p-4 space-y-4 text-sm">
            {turns.map((turn) => (
              <div
                key={turn.id}
                className={`flex min-w-0 max-w-full gap-2.5 ${
                  turn.role === "user" ? "justify-end" : "justify-start"
                }`}
              >
                <div
                  className={`space-y-2.5 min-w-0 ${
                    turn.role === "user"
                      ? "max-w-[85%] rounded-2xl rounded-tr-xs bg-openbook-700 px-4 py-2.5 text-white shadow-xs break-words"
                      : "w-full max-w-full px-1"
                  }`}
                >
                  {turn.content && (
                    turn.role === "user" ? (
                      <p className="whitespace-pre-wrap break-words [overflow-wrap:anywhere] leading-relaxed">
                        {turn.content}
                      </p>
                    ) : (
                      <div className="prose prose-sm max-w-none text-openbook-950 leading-relaxed break-words [&>p]:mb-2 [&>p:last-child]:mb-0 [&>ul]:list-disc [&>ul]:pl-4 [&>ol]:list-decimal [&>ol]:pl-4 [&>ul]:my-1.5 [&>ol]:my-1.5 [&>li]:my-0.5 [&_a]:text-openbook-600 [&_a]:underline [&_strong]:font-semibold [&_code]:rounded [&_code]:bg-openbook-100 [&_code]:px-1 [&_code]:py-0.5 [&_code]:text-xs [&_pre]:my-2 [&_pre]:overflow-x-auto [&_pre]:rounded-lg [&_pre]:bg-openbook-900 [&_pre]:p-2.5 [&_pre]:text-white">
                        <ReactMarkdown remarkPlugins={[remarkGfm]}>
                          {turn.content}
                        </ReactMarkdown>
                      </div>
                    )
                  )}

                  {/* Render Book & Ticket Cards if present */}
                  {turn.functionCalls && turn.functionCalls.length > 0 && (
                    <div className="mt-2 min-w-0 max-w-full space-y-3 border-t border-openbook-line/60 pt-2">
                      {turn.functionCalls.map((call, idx) => {
                        // 1. Book Cards
                        if (call.name === "display_book_cards") {
                          const books = (call.parameters ||
                            []) as BookToolResult[];
                          if (!Array.isArray(books) || books.length === 0)
                            return null;

                          return (
                            <div key={idx} className="min-w-0 max-w-full space-y-2">
                              <span className="text-[11px] font-semibold text-openbook-700 tracking-wider uppercase">
                                Recommended Books ({books.length})
                              </span>
                              <div className="grid grid-cols-1 gap-2">
                                {books.map((book) => (
                                  <ChatBookCard
                                    key={book.id}
                                    book={book}
                                    onNavigate={() => setIsOpen(false)}
                                  />
                                ))}
                              </div>
                            </div>
                          );
                        }

                        // 2. Proposed Ticket Card (New Proposal)
                        if (call.name === "propose_ticket") {
                          const proposal = call.parameters as TicketProposal;
                          if (!proposal) return null;

                          return (
                            <div key={idx} className="min-w-0 max-w-full space-y-1.5">
                              <span className="text-[11px] font-semibold text-openbook-700 tracking-wider uppercase">
                                Ticket Request Preview
                              </span>
                              <ChatTicketCard
                                proposal={proposal}
                                onNavigate={() => setIsOpen(false)}
                              />
                            </div>
                          );
                        }

                        // 3. Display Existing Ticket Cards (Follow-up)
                        if (call.name === "display_ticket_cards") {
                          const tickets = (call.parameters ||
                            []) as Ticket[];
                          if (!Array.isArray(tickets) || tickets.length === 0)
                            return null;

                          return (
                            <div key={idx} className="min-w-0 max-w-full space-y-2">
                              <span className="text-[11px] font-semibold text-openbook-700 tracking-wider uppercase">
                                Your Tickets ({tickets.length})
                              </span>
                              <div className="min-w-0 max-w-full space-y-2.5">
                                {tickets.map((ticket) => (
                                  <ChatTicketCard
                                    key={ticket.id}
                                    initialTicket={ticket}
                                    onNavigate={() => setIsOpen(false)}
                                  />
                                ))}
                              </div>
                            </div>
                          );
                        }

                        // 4. Display Order Cards
                        if (call.name === "display_order_cards") {
                          const orders = (call.parameters ||
                            []) as OrderSummary[];
                          if (!Array.isArray(orders) || orders.length === 0)
                            return null;

                          return (
                            <div key={idx} className="min-w-0 max-w-full space-y-2">
                              <span className="text-[11px] font-semibold text-openbook-700 tracking-wider uppercase">
                                Your Orders ({orders.length})
                              </span>
                              <div className="min-w-0 max-w-full space-y-2">
                                {orders.map((order) => (
                                  <ChatOrderCard
                                    key={order.orderId}
                                    order={order}
                                    disabled={isLoading}
                                    onSelect={(orderId) =>
                                      sendUserMessage(`Order #${orderId}`)
                                    }
                                    onNavigate={() => setIsOpen(false)}
                                  />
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
              </div>
            ))}

            {/* Typing Indicator */}
            {isLoading && (
              <div className="flex items-center gap-2.5 text-openbook-800">
                <Loader2 className="h-3.5 w-3.5 animate-spin text-openbook-600" />
                <span>Thinking & processing your request...</span>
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
                  placeholder="Ask for book recommendations or manage tickets..."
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
