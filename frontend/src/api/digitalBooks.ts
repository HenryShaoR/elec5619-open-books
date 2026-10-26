import { ApiError, send } from "./auth";
import type { BookCandidate, BookResponse } from "../types/book";

export interface EbookLookupResponse extends BookCandidate {
  format: "PAPER" | "EBOOK" | "AUDIOBOOK" | "UNKNOWN";
}

const digitalBooks = {
  EBOOK: {
    contentType: "application/epub+zip",
    friendlyName: "eBook",
  },
  AUDIOBOOK: {
    contentType: "audio/mpeg",
    friendlyName: "Audiobook",
  },
};

export async function lookupEbookIsbn(
  isbn: string,
): Promise<EbookLookupResponse> {
  const encoded = encodeURIComponent(isbn);
  const [candidate, classification] = await Promise.all([
    send<BookCandidate>("GET", `/api/admin/books/external/isbn/${encoded}`),
    send<{ format: EbookLookupResponse["format"] }>(
      "GET",
      `/api/admin/books/external/format/${encoded}`,
    ),
  ]);
  return { ...candidate, format: classification.format };
}

export interface digitalBookUploadPayload {
  title: string;
  authors: string[];
  isbn13: string;
  pageNumber: number | null;
  description: string;
  coverImage: string;
  publishYear: string | null;
  publisher: string | null;
  buyPrice: number | null;
  tags?: string[];
}

export interface PresignedUploadResponse {
  uploadUrl: string;
  storageKey: string;
  expiresInSeconds: number;
}

export async function uploadDigitalBook(
  book: digitalBookUploadPayload,
  content: File,
  contentType: "EBOOK" | "AUDIOBOOK",
): Promise<BookResponse> {
  // Step 1: Request presigned upload URL from backend
  const presignRes = await send<PresignedUploadResponse>(
    "POST",
    "/api/admin/books/digital/upload-url",
    {
      assetType: contentType,
      filename: content.name,
      contentType: content.type || digitalBooks[contentType].contentType,
    },
  );

  // Step 2: Upload directly to S3 via PUT (zero server bandwidth)
  let uploadRes: Response;
  try {
    uploadRes = await fetch(presignRes.uploadUrl, {
      method: "PUT",
      headers: {
        "Content-Type": content.type || digitalBooks[contentType].contentType,
      },
      body: content,
    });
  } catch {
    throw new ApiError(
      0,
      `Failed to upload ${digitalBooks[contentType].friendlyName} to cloud storage.`,
    );
  }

  if (!uploadRes.ok) {
    throw new ApiError(
      uploadRes.status,
      `Failed to upload ${digitalBooks[contentType].friendlyName} file to object storage.`,
    );
  }

  // Step 3: Register digital edition metadata with backend
  return await send<BookResponse>("POST", "/api/admin/books/digital", {
    ...book,
    storageKey: presignRes.storageKey,
  });
}

export async function checkDigitalBookEntitlement(
  editionId: number,
): Promise<{ owned: boolean }> {
  try {
    return await send<{ owned: boolean }>(
      "GET",
      `/api/ebooks/${editionId}/entitlement`,
    );
  } catch {
    return { owned: false };
  }
}

export async function fetchEbookContent(
  editionId: number | string,
  bookType: "eBook" | "audiobook",
): Promise<ArrayBuffer> {
  let metaRes: Response;
  try {
    metaRes = await fetch(`/api/ebooks/${editionId}/content`, {
      credentials: "include",
    });
  } catch {
    throw new ApiError(0, "Can't reach the server.");
  }

  if (!metaRes.ok) {
    if (metaRes.status === 401) {
      throw new ApiError(401, `Please sign in to read this ${bookType}.`);
    }
    if (metaRes.status === 403) {
      throw new ApiError(
        403,
        `You do not own an active license for this ${bookType}.`,
      );
    }
    if (metaRes.status === 404) {
      throw new ApiError(
        404,
        `This ${bookType} file is currently unavailable in storage.`,
      );
    }
    throw new ApiError(metaRes.status, `Failed to load ${bookType} content.`);
  }

  const meta = await metaRes.json().catch(() => null);
  if (!meta?.url) {
    throw new ApiError(500, `Failed to retrieve ${bookType} URL.`);
  }

  let response: Response;
  try {
    response = await fetch(meta.url, {
      credentials: "omit",
    });
  } catch {
    throw new ApiError(
      0,
      `Failed to fetch ${bookType} file from cloud storage.`,
    );
  }

  if (!response.ok) {
    throw new ApiError(response.status, `Failed to load ${bookType} content.`);
  }

  return response.arrayBuffer();
}

export interface EbookProgressResponse {
  location: string | null;
  lastReadAt: string | null;
}

export async function getEbookProgress(
  editionId: number | string,
): Promise<EbookProgressResponse> {
  try {
    return await send<EbookProgressResponse>(
      "GET",
      `/api/ebooks/${editionId}/progress`,
    );
  } catch (err) {
    if (err instanceof ApiError && err.status === 404) {
      return { location: null, lastReadAt: null };
    }
    throw err;
  }
}

export async function saveEbookProgress(
  editionId: number | string,
  location: string,
): Promise<void> {
  await send<void>("PUT", `/api/ebooks/${editionId}/progress`, { location });
}

export async function getAudiobookContentUrl(
  editionId: number | string,
): Promise<string> {
  let metaRes: Response;
  try {
    metaRes = await fetch(`/api/audiobooks/${editionId}/content`, {
      credentials: "include",
    });
  } catch {
    throw new ApiError(0, "Can't reach the server.");
  }

  if (!metaRes.ok) {
    if (metaRes.status === 401) {
      throw new ApiError(401, "Please sign in to listen to this audiobook.");
    }
    if (metaRes.status === 403) {
      throw new ApiError(
        403,
        "You do not own an active license for this audiobook.",
      );
    }
    if (metaRes.status === 404) {
      throw new ApiError(
        404,
        "This audiobook audio file is currently unavailable in storage.",
      );
    }
    throw new ApiError(metaRes.status, "Failed to load audiobook content.");
  }

  const meta = await metaRes.json().catch(() => null);
  if (!meta?.url) {
    throw new ApiError(500, "Failed to retrieve audiobook streaming URL.");
  }

  return meta.url;
}

export async function getAudiobookProgress(
  editionId: number | string,
): Promise<{ location: string | null; lastReadAt: string | null }> {
  try {
    return await send<{ location: string | null; lastReadAt: string | null }>(
      "GET",
      `/api/audiobooks/${editionId}/progress`,
    );
  } catch (err) {
    if (err instanceof ApiError && err.status === 404) {
      return { location: null, lastReadAt: null };
    }
    throw err;
  }
}

export async function saveAudiobookProgress(
  editionId: number | string,
  locationSeconds: number,
): Promise<void> {
  await send<void>("PUT", `/api/audiobooks/${editionId}/progress`, {
    location: String(Math.floor(locationSeconds)),
  });
}
