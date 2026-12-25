export interface DriveFileItem {
  id: string;
  name: string;
  size?: string;
  mimeType: string;
  modifiedTime?: string;
  webViewLink?: string;
  webContentLink?: string;
  shared?: boolean;
}

export class DriveAuthError extends Error {
  constructor(message = 'Срок действия входа истёк. Войдите через Google снова.') {
    super(message);
    this.name = 'DriveAuthError';
  }
}

const DRIVE_API = 'https://www.googleapis.com/drive/v3';
const DRIVE_UPLOAD_API = 'https://www.googleapis.com/upload/drive/v3';
// 16 MiB chunks (multiple of 256 KiB required by Google Drive Resumable Upload API)
const CHUNK_SIZE = 16 * 1024 * 1024;
const MAX_CHUNK_RETRIES = 3;

export function getDirectDownloadUrl(fileId: string): string {
  return `https://drive.google.com/uc?export=download&id=${encodeURIComponent(fileId)}`;
}

async function parseErrorMessage(res: Response, fallback: string): Promise<string> {
  try {
    const body = await res.json();
    const msg = body?.error?.message;
    if (typeof msg === 'string' && msg.trim()) return msg;
  } catch {
    // ignore non-JSON body
  }
  return fallback;
}

export async function listAppFiles(accessToken: string): Promise<DriveFileItem[]> {
  const params = new URLSearchParams({
    q: 'trashed = false',
    orderBy: 'modifiedTime desc',
    pageSize: '25',
    fields: 'files(id,name,size,mimeType,modifiedTime,webViewLink,webContentLink,shared)',
  });
  const res = await fetch(`${DRIVE_API}/files?${params.toString()}`, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (res.status === 401) throw new DriveAuthError();
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, 'Не удалось получить список файлов Google Drive.'));
  }
  const data = (await res.json()) as { files?: DriveFileItem[] };
  return Array.isArray(data.files) ? data.files : [];
}

function sendChunkXhr(
  uploadUrl: string,
  chunk: Blob,
  start: number,
  end: number,
  total: number,
  mimeType: string,
  onChunkProgress: (loadedInChunk: number) => void,
): Promise<{ status: number; responseText: string; rangeHeader: string | null }> {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('PUT', uploadUrl, true);
    xhr.setRequestHeader('Content-Type', mimeType);
    if (total > 0) {
      xhr.setRequestHeader('Content-Range', `bytes ${start}-${end - 1}/${total}`);
    }

    xhr.upload.onprogress = (ev) => {
      if (ev.lengthComputable) onChunkProgress(ev.loaded);
    };

    xhr.onload = () => {
      resolve({
        status: xhr.status,
        responseText: xhr.responseText,
        rangeHeader: xhr.getResponseHeader('Range'),
      });
    };

    xhr.onerror = () => reject(new Error('Сетевая ошибка при отправке фрагмента файла.'));
    xhr.send(chunk);
  });
}

function parseCommittedEnd(rangeHeader: string | null, fallbackNextOffset: number): number {
  if (!rangeHeader) return fallbackNextOffset;
  const match = /bytes=0-(\d+)/i.exec(rangeHeader);
  if (!match) return fallbackNextOffset;
  const lastByte = Number(match[1]);
  return Number.isFinite(lastByte) ? lastByte + 1 : fallbackNextOffset;
}

/**
 * Real chunked Google Drive Resumable Upload (16 MiB per chunk).
 * Streams multi-GB files directly from disk via File.slice() without loading them into RAM.
 */
export async function uploadFileResumable(
  accessToken: string,
  file: File,
  onProgress?: (loaded: number, total: number) => void,
): Promise<DriveFileItem> {
  const mimeType = file.type || 'application/octet-stream';
  const total = file.size;

  const initRes = await fetch(
    `${DRIVE_UPLOAD_API}/files?uploadType=resumable&fields=id,name,size,mimeType,modifiedTime,webViewLink,webContentLink,shared`,
    {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${accessToken}`,
        'Content-Type': 'application/json; charset=UTF-8',
        'X-Upload-Content-Type': mimeType,
        'X-Upload-Content-Length': String(total),
      },
      body: JSON.stringify({
        name: file.name,
        mimeType,
        description: 'DRAVEN game cache archive',
      }),
    },
  );

  if (initRes.status === 401) throw new DriveAuthError();
  if (!initRes.ok) {
    throw new Error(await parseErrorMessage(initRes, 'Не удалось начать загрузку файла на Google Drive.'));
  }

  const uploadUrl = initRes.headers.get('Location');
  if (!uploadUrl) {
    throw new Error('Google Drive не вернул адрес для загрузки файла.');
  }

  let offset = 0;
  while (offset < total || total === 0) {
    const end = Math.min(offset + CHUNK_SIZE, total);
    const chunk = file.slice(offset, end);

    let result: { status: number; responseText: string; rangeHeader: string | null } | null = null;
    let lastError: Error | null = null;

    for (let attempt = 0; attempt < MAX_CHUNK_RETRIES; attempt++) {
      try {
        result = await sendChunkXhr(uploadUrl, chunk, offset, end, total, mimeType, (inChunk) => {
          onProgress?.(Math.min(offset + inChunk, total), total);
        });
        if (result.status === 401) throw new DriveAuthError();
        if (result.status === 503 || result.status === 502 || result.status === 500 || result.status === 429) {
          lastError = new Error(`Временный ответ Google Drive (HTTP ${result.status}).`);
          await new Promise((r) => setTimeout(r, 1000 * (attempt + 1)));
          continue;
        }
        break;
      } catch (err) {
        if (err instanceof DriveAuthError) throw err;
        lastError = err instanceof Error ? err : new Error('Ошибка отправки фрагмента.');
        await new Promise((r) => setTimeout(r, 1000 * (attempt + 1)));
      }
    }

    if (!result) {
      throw lastError ?? new Error('Не удалось загрузить фрагмент файла на Google Drive.');
    }

    if (result.status === 200 || result.status === 201) {
      onProgress?.(total, total);
      try {
        return JSON.parse(result.responseText) as DriveFileItem;
      } catch {
        throw new Error('Не удалось прочитать ответ Google Drive после завершения загрузки.');
      }
    }

    if (result.status === 308) {
      offset = parseCommittedEnd(result.rangeHeader, end);
      onProgress?.(offset, total);
      continue;
    }

    let message = `Ошибка загрузки (HTTP ${result.status}).`;
    try {
      const parsed = JSON.parse(result.responseText);
      if (parsed?.error?.message) message = parsed.error.message;
    } catch {
      // keep default message
    }
    throw new Error(message);
  }

  throw new Error('Загрузка завершилась неожиданно без подтверждения от Google Drive.');
}

export interface ResumableUploadSession {
  uploadUrl: string;
  total: number;
  offset: number;
  sendChunk: (
    chunk: Uint8Array,
    isFinal: boolean,
    onChunkProgress?: (loadedInChunk: number) => void,
    signal?: AbortSignal,
  ) => Promise<DriveFileItem | null>;
}

/**
 * Starts a Google Drive Resumable Upload session for a known exact total byte size.
 * Allows streaming generated 16 MiB chunks directly to Google Drive with minimal RAM usage.
 * Every non-final chunk MUST be a multiple of 256 KiB (DRIVE_CHUNK_SIZE = 16 MiB).
 */
export const DRIVE_CHUNK_SIZE = CHUNK_SIZE;

export async function createResumableUploadSession(
  accessToken: string,
  fileName: string,
  mimeType: string,
  totalBytes: number,
  description = 'DRAVEN HD 1.4 GB game cache archive (2K PBR + 48kHz audio)',
): Promise<ResumableUploadSession> {
  const initRes = await fetch(
    `${DRIVE_UPLOAD_API}/files?uploadType=resumable&fields=id,name,size,mimeType,modifiedTime,webViewLink,webContentLink,shared`,
    {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${accessToken}`,
        'Content-Type': 'application/json; charset=UTF-8',
        'X-Upload-Content-Type': mimeType,
        'X-Upload-Content-Length': String(totalBytes),
      },
      body: JSON.stringify({
        name: fileName,
        mimeType,
        description,
      }),
    },
  );

  if (initRes.status === 401) throw new DriveAuthError();
  if (!initRes.ok) {
    throw new Error(await parseErrorMessage(initRes, 'Не удалось начать загрузку 1.4 ГБ архива на Google Drive.'));
  }

  const uploadUrl = initRes.headers.get('Location');
  if (!uploadUrl) {
    throw new Error('Google Drive не вернул адрес для потоковой загрузки.');
  }

  const session: ResumableUploadSession = {
    uploadUrl,
    total: totalBytes,
    offset: 0,
    async sendChunk(chunk, isFinal, onChunkProgress, signal) {
      if (signal?.aborted) {
        throw new DOMException('Загрузка отменена пользователем.', 'AbortError');
      }
      if (!isFinal && chunk.byteLength % (256 * 1024) !== 0) {
        throw new Error(`Промежуточный чанк (${chunk.byteLength} Б) не кратен 256 КиБ.`);
      }
      const start = session.offset;
      const end = start + chunk.byteLength;
      // Copy into a plain ArrayBuffer-backed Blob for broad browser compatibility
      const blob = new Blob([chunk as unknown as BlobPart], { type: mimeType });

      let result: { status: number; responseText: string; rangeHeader: string | null } | null = null;
      let lastError: Error | null = null;

      for (let attempt = 0; attempt < MAX_CHUNK_RETRIES; attempt++) {
        if (signal?.aborted) {
          throw new DOMException('Загрузка отменена пользователем.', 'AbortError');
        }
        try {
          const chunkRes = await new Promise<{ status: number; responseText: string; rangeHeader: string | null }>((resolve, reject) => {
            const xhr = new XMLHttpRequest();
            xhr.open('PUT', uploadUrl, true);
            xhr.setRequestHeader('Content-Type', mimeType);
            xhr.setRequestHeader('Content-Range', `bytes ${start}-${end - 1}/${totalBytes}`);

            const onAbort = () => {
              xhr.abort();
              reject(new DOMException('Загрузка отменена пользователем.', 'AbortError'));
            };
            signal?.addEventListener('abort', onAbort, { once: true });

            xhr.upload.onprogress = (ev) => {
              if (ev.lengthComputable) onChunkProgress?.(ev.loaded);
            };
            xhr.onload = () => {
              signal?.removeEventListener('abort', onAbort);
              resolve({
                status: xhr.status,
                responseText: xhr.responseText,
                rangeHeader: xhr.getResponseHeader('Range'),
              });
            };
            xhr.onerror = () => {
              signal?.removeEventListener('abort', onAbort);
              reject(new Error('Сетевая ошибка при отправке чанка в Google Drive.'));
            };
            xhr.send(blob);
          });

          if (chunkRes.status === 401) throw new DriveAuthError();
          if (
            chunkRes.status === 503 ||
            chunkRes.status === 502 ||
            chunkRes.status === 500 ||
            chunkRes.status === 429
          ) {
            lastError = new Error(`Временный ответ Google Drive (HTTP ${chunkRes.status}).`);
            await new Promise((r) => setTimeout(r, 1200 * (attempt + 1)));
            continue;
          }
          result = chunkRes;
          break;
        } catch (err) {
          if (err instanceof DriveAuthError) throw err;
          if (err instanceof DOMException && err.name === 'AbortError') throw err;
          lastError = err instanceof Error ? err : new Error('Ошибка отправки чанка.');
          await new Promise((r) => setTimeout(r, 1200 * (attempt + 1)));
        }
      }

      if (!result) {
        throw lastError ?? new Error('Не удалось отправить фрагмент 1.4 ГБ архива.');
      }

      if (result.status === 200 || result.status === 201) {
        session.offset = totalBytes;
        onChunkProgress?.(chunk.byteLength);
        return JSON.parse(result.responseText) as DriveFileItem;
      }

      if (result.status === 308) {
        const committed = parseCommittedEnd(result.rangeHeader, end);
        if (committed !== end) {
          throw new Error(
            `Google Drive подтвердил неполный чанк (${committed} вместо ${end}). Повторите загрузку.`,
          );
        }
        session.offset = committed;
        return null;
      }

      let message = `Ошибка загрузки (HTTP ${result.status}).`;
      try {
        const parsed = JSON.parse(result.responseText);
        if (parsed?.error?.message) message = parsed.error.message;
      } catch {
        // keep default message
      }
      throw new Error(message);
    },
  };

  return session;
}

export async function makeFilePublicReadable(accessToken: string, fileId: string): Promise<void> {
  const res = await fetch(`${DRIVE_API}/files/${encodeURIComponent(fileId)}/permissions`, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      role: 'reader',
      type: 'anyone',
    }),
  });
  if (res.status === 401) throw new DriveAuthError();
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, 'Не удалось открыть доступ по ссылке.'));
  }
}

export async function deleteDriveFile(accessToken: string, fileId: string): Promise<void> {
  const res = await fetch(`${DRIVE_API}/files/${encodeURIComponent(fileId)}`, {
    method: 'DELETE',
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (res.status === 401) throw new DriveAuthError();
  if (!res.ok && res.status !== 204) {
    throw new Error(await parseErrorMessage(res, 'Не удалось удалить файл из Google Drive.'));
  }
}

export function formatBytes(bytes?: string | number): string {
  const n = typeof bytes === 'string' ? Number(bytes) : bytes ?? 0;
  if (!Number.isFinite(n) || n <= 0) return '—';
  if (n < 1024) return `${n} Б`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} КБ`;
  if (n < 1024 * 1024 * 1024) return `${(n / (1024 * 1024)).toFixed(2)} МБ`;
  return `${(n / (1024 * 1024 * 1024)).toFixed(2)} ГБ`;
}
