import { post } from "./auth";

export interface ChatMessage {
  role: "user" | "assistant" | "model";
  content: string;
}

export interface BookToolResult {
  id: number;
  title: string;
  authors: string[];
  isbn?: string | null;
  description?: string | null;
  tags?: string[];
  coverImage?: string | null;
}

export interface AiFunctionCall {
  name: string;
  parameters: unknown;
}

export interface ChatRequest {
  messages: ChatMessage[];
}

export interface ChatResponse {
  reply: string;
  functionCalls: AiFunctionCall[];
}

/**
 * Sends conversation messages to the AI Chatbot endpoint.
 */
export async function sendChatMessage(
  messages: ChatMessage[],
): Promise<ChatResponse> {
  return post<ChatResponse>("/api/chat", { messages });
}

