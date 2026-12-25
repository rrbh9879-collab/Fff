import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Copy,
  Download,
  ExternalLink,
  FolderUp,
  HardDrive,
  Link2,
  Loader2,
  Package,
  RefreshCw,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import {
  deleteDriveFile,
  DriveAuthError,
  DriveFileItem,
  formatBytes,
  getDirectDownloadUrl,
  listAppFiles,
  makeFilePublicReadable,
  uploadFileResumable,
} from '../lib/googleDrive';
import {
  generateAndSaveHdCacheToDisk,
  generateAndUploadHdCacheToDrive,
  getHdPackExactZipSize,
  HD_CACHE_FILENAME,
  HdProgress,
  isDirectDiskSaveSupported,
} from '../lib/hdCacheGenerator';

interface DriveCacheUploaderProps {
  accessToken: string | null;
  userEmail: string | null;
  isSigningIn: boolean;
  onSignIn: () => void;
  onAuthExpired: () => void;
  onToast: (msg: string) => void;
}

type ConfirmAction =
  | { type: 'share'; file: DriveFileItem }
  | { type: 'delete'; file: DriveFileItem };

function formatEta(seconds: number | null): string {
  if (seconds === null || !Number.isFinite(seconds) || seconds < 0) return '—';
  if (seconds < 60) return `${seconds} с`;
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${m} мин ${s} с`;
}

export function DriveCacheUploader({
  accessToken,
  userEmail,
  isSigningIn,
  onSignIn,
  onAuthExpired,
  onToast,
}: DriveCacheUploaderProps) {
  const inputRef = useRef<HTMLInputElement | null>(null);
  const hdAbortRef = useRef<AbortController | null>(null);
  const hdMeta = useMemo(() => getHdPackExactZipSize(), []);
  const diskSaveSupported = useMemo(() => isDirectDiskSaveSupported(), []);

  const [files, setFiles] = useState<DriveFileItem[]>([]);
  const [loadingList, setLoadingList] = useState(false);
  const [listError, setListError] = useState<string | null>(null);
  const [dragOver, setDragOver] = useState(false);

  const [uploadingName, setUploadingName] = useState<string | null>(null);
  const [uploadProgress, setUploadProgress] = useState(0);
  const [uploadLoaded, setUploadLoaded] = useState(0);
  const [uploadTotal, setUploadTotal] = useState(0);
  const [uploadError, setUploadError] = useState<string | null>(null);

  const [hdBusyMode, setHdBusyMode] = useState<'drive' | 'disk' | null>(null);
  const [hdProgress, setHdProgress] = useState<HdProgress | null>(null);
  const [hdUploadedFile, setHdUploadedFile] = useState<DriveFileItem | null>(null);

  const [confirmAction, setConfirmAction] = useState<ConfirmAction | null>(null);
  const [actionBusy, setActionBusy] = useState(false);

  const anyBusy = Boolean(uploadingName) || Boolean(hdBusyMode);

  const fetchFiles = useCallback(async () => {
    if (!accessToken) {
      setFiles([]);
      return;
    }
    setLoadingList(true);
    setListError(null);
    try {
      const items = await listAppFiles(accessToken);
      setFiles(items);
    } catch (err) {
      if (err instanceof DriveAuthError) {
        onAuthExpired();
        return;
      }
      setListError(err instanceof Error ? err.message : 'Не удалось загрузить список файлов.');
    } finally {
      setLoadingList(false);
    }
  }, [accessToken, onAuthExpired]);

  useEffect(() => {
    if (accessToken) {
      void fetchFiles();
    } else {
      setFiles([]);
    }
  }, [accessToken, fetchFiles]);

  useEffect(() => {
    return () => {
      hdAbortRef.current?.abort();
    };
  }, []);

  async function uploadSingleFile(file: File) {
    if (!accessToken) {
      onSignIn();
      return;
    }
    setUploadError(null);
    setUploadingName(file.name);
    setUploadProgress(0);
    setUploadLoaded(0);
    setUploadTotal(file.size);
    try {
      await uploadFileResumable(accessToken, file, (loaded, total) => {
        setUploadLoaded(loaded);
        setUploadTotal(total);
        setUploadProgress(total > 0 ? Math.round((loaded / total) * 100) : 0);
      });
      onToast(`Загружено на Google Drive: ${file.name}`);
      await fetchFiles();
    } catch (err) {
      if (err instanceof DriveAuthError) {
        onAuthExpired();
        return;
      }
      setUploadError(err instanceof Error ? err.message : 'Ошибка загрузки файла.');
    } finally {
      setUploadingName(null);
      setUploadProgress(0);
      if (inputRef.current) inputRef.current.value = '';
    }
  }

  async function handleUploadBundledCache(fileName: string) {
    if (!accessToken) {
      onSignIn();
      return;
    }
    setUploadError(null);
    try {
      setUploadingName(fileName);
      const res = await fetch(`/downloads/${fileName}`);
      if (!res.ok) throw new Error(`Не удалось получить архив ${fileName} с сайта.`);
      const blob = await res.blob();
      const cacheFile = new File([blob], fileName, { type: 'application/zip' });
      await uploadSingleFile(cacheFile);
    } catch (err) {
      setUploadingName(null);
      setUploadError(err instanceof Error ? err.message : 'Ошибка подготовки кэша.');
    }
  }

  async function handleHdUploadToDrive() {
    if (!accessToken) {
      onSignIn();
      return;
    }
    setUploadError(null);
    setHdUploadedFile(null);
    const ac = new AbortController();
    hdAbortRef.current = ac;
    setHdBusyMode('drive');
    try {
      const uploaded = await generateAndUploadHdCacheToDrive(
        accessToken,
        (p) => setHdProgress(p),
        ac.signal,
      );
      setHdUploadedFile(uploaded);
      onToast(`Готово! Загружено ${formatBytes(uploaded.size || hdMeta.totalBytes)} в Google Drive`);
      await fetchFiles();
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') {
        onToast('Загрузка 1.4 ГБ отменена');
        return;
      }
      if (err instanceof DriveAuthError) {
        onAuthExpired();
        return;
      }
      setUploadError(err instanceof Error ? err.message : 'Ошибка загрузки 1.4 ГБ кэша в Google Drive.');
    } finally {
      hdAbortRef.current = null;
      setHdBusyMode(null);
      setHdProgress(null);
    }
  }

  async function handleHdSaveToDisk() {
    setUploadError(null);
    const ac = new AbortController();
    hdAbortRef.current = ac;
    setHdBusyMode('disk');
    try {
      const saved = await generateAndSaveHdCacheToDisk(
        (p) => setHdProgress(p),
        ac.signal,
      );
      if (saved) {
        onToast(`Сохранено на диск: ${HD_CACHE_FILENAME} (${formatBytes(hdMeta.totalBytes)})`);
      }
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') {
        onToast('Сохранение 1.4 ГБ отменено');
        return;
      }
      setUploadError(err instanceof Error ? err.message : 'Не удалось сохранить 1.4 ГБ архив на диск.');
    } finally {
      hdAbortRef.current = null;
      setHdBusyMode(null);
      setHdProgress(null);
    }
  }

  async function executeConfirmedAction() {
    if (!confirmAction || !accessToken) return;
    setActionBusy(true);
    try {
      if (confirmAction.type === 'share') {
        await makeFilePublicReadable(accessToken, confirmAction.file.id);
        onToast('Доступ по ссылке открыт — скопируйте прямую ссылку для игры');
      } else {
        await deleteDriveFile(accessToken, confirmAction.file.id);
        onToast(`Удалено из Google Drive: ${confirmAction.file.name}`);
      }
      setConfirmAction(null);
      await fetchFiles();
    } catch (err) {
      if (err instanceof DriveAuthError) {
        setConfirmAction(null);
        onAuthExpired();
        return;
      }
      onToast(err instanceof Error ? err.message : 'Операция не выполнена.');
    } finally {
      setActionBusy(false);
    }
  }

  function copyLink(url: string, label: string) {
    navigator.clipboard
      ?.writeText(url)
      .then(() => onToast(`${label} скопирована`))
      .catch(() => onToast('Не удалось скопировать ссылку'));
  }

  const hdPct =
    hdProgress && hdProgress.totalBytes > 0
      ? Math.min(100, Math.round((hdProgress.bytesDone / hdProgress.totalBytes) * 100))
      : 0;

  return (
    <section id="cache-upload" className="max-w-6xl mx-auto px-4 sm:px-6 py-16 border-b border-[#1E2736]">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-6">
        <div>
          <p className="font-mono text-xs text-[#F5A623] mb-1">
            Временный раздел · прямая потоковая загрузка в твой Google Диск
          </p>
          <h2
            className="text-3xl sm:text-4xl font-bold text-[#F1F5F9]"
            style={{ fontFamily: 'var(--font-display)' }}
          >
            КЭШ 1.4 ГБ И ЗАГРУЗКА НА GOOGLE DRIVE
          </h2>
          <p className="text-sm text-[#94A3B8] mt-1 max-w-2xl">
            Полный HD-пакет собирается потоком прямо в браузере (чанки по 16 МБ) и уходит напрямую
            в твой Google Диск или на диск устройства — без нагрузки и сбоев на сервере сайта.
            После загрузки открой доступ по ссылке и отправь её сюда, чтобы вшить в APK.
          </p>
        </div>
        {accessToken && (
          <button
            onClick={() => void fetchFiles()}
            disabled={loadingList}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg border border-[#2C3A4E] bg-[#141B26] hover:border-[#F5A623] text-xs font-medium text-[#CBD5E1] cursor-pointer disabled:opacity-50 self-start sm:self-auto"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loadingList ? 'animate-spin' : ''}`} />
            Обновить список
          </button>
        )}
      </div>

      {/* Prominent 1.40 GiB HD Cache Pack card (works for disk download even before sign-in) */}
      <div className="mb-6 rounded-2xl border border-[#F5A623]/45 bg-[#121926] p-6 sm:p-7">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-6">
          <div className="space-y-2 max-w-2xl">
            <div className="flex flex-wrap items-center gap-2.5 text-xs font-mono">
              <span className="inline-flex items-center gap-1.5 text-[#F5A623] font-semibold">
                <HardDrive className="w-4 h-4" />
                {HD_CACHE_FILENAME}
              </span>
              <span className="text-[#CBD5E1]">{formatBytes(hdMeta.totalBytes)}</span>
              <span className="text-[#64748B]">·</span>
              <span className="text-[#94A3B8]">{hdMeta.fileCount} файлов (CRC-32)</span>
            </div>
            <h3 className="text-lg sm:text-xl font-bold text-[#F1F5F9]">
              Полный HD-пакет кэша ({hdMeta.mapCount} карт + {hdMeta.skinCount} скинов + {hdMeta.audioCount} аудио)
            </h3>
            <p className="text-xs sm:text-sm text-[#94A3B8] leading-relaxed">
              Настоящий валидный ZIP без пустых нулей: <span className="text-[#CBD5E1]">{hdMeta.skinCount} PBR-текстур 2048×2048</span>{' '}
              для всех скинов из игры,{' '}
              <span className="text-[#CBD5E1]">{hdMeta.mapCount} текстур 1024×1024</span>{' '}
              отдельно под каждую из 48 карт из <span className="font-mono text-[#CBD5E1]">GameCatalog.java</span>,{' '}
              <span className="text-[#CBD5E1]">{hdMeta.audioCount} стерео WAV-треков 48 кГц</span> и манифест{' '}
              <span className="font-mono text-[#CBD5E1]">cache_manifest_hd.json</span>.
            </p>
            <p className="text-[11px] text-[#64748B]">
              Доступа к твоему Google Диску у сервера нет: загрузка идёт напрямую из этого окна после
              входа через Google (разрешение только на созданные файлы).
            </p>
          </div>

          <div className="flex flex-col sm:flex-row lg:flex-col gap-2.5 shrink-0 min-w-[230px]">
            <button
              onClick={() => void handleHdUploadToDrive()}
              disabled={anyBusy || isSigningIn}
              className="inline-flex items-center justify-center gap-2 px-5 py-3 rounded-xl bg-[#F5A623] hover:bg-[#FFB840] text-[#0C1016] text-xs sm:text-sm font-bold cursor-pointer disabled:opacity-50"
            >
              {hdBusyMode === 'drive' ? (
                <Loader2 className="w-4 h-4 animate-spin" />
              ) : (
                <Upload className="w-4 h-4" />
              )}
              {accessToken ? 'Загрузить 1.4 ГБ в Google Drive' : 'Войти и загрузить 1.4 ГБ'}
            </button>

            <button
              onClick={() => void handleHdSaveToDisk()}
              disabled={anyBusy}
              className="inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl bg-[#1A2433] hover:bg-[#223044] border border-[#2C3A4E] text-[#F1F5F9] text-xs font-semibold cursor-pointer disabled:opacity-50"
            >
              {hdBusyMode === 'disk' ? (
                <Loader2 className="w-4 h-4 animate-spin" />
              ) : (
                <Download className="w-4 h-4 text-[#F5A623]" />
              )}
              Скачать 1.4 ГБ на диск
            </button>
            {!diskSaveSupported && (
              <p className="text-[10px] text-[#94A3B8] text-center">
                Для прямой записи на диск нужен Chrome/Edge; здесь лучше «В Google Drive».
              </p>
            )}
          </div>
        </div>

        {/* Live HD streaming progress */}
        {hdBusyMode && hdProgress && (
          <div className="mt-5 rounded-xl border border-[#3E3320] bg-[#0C1016] p-4 space-y-2.5">
            <div className="flex flex-wrap items-center justify-between gap-3 text-xs">
              <span className="font-medium text-[#F1F5F9] inline-flex items-center gap-2 min-w-0">
                <Loader2 className="w-3.5 h-3.5 text-[#F5A623] animate-spin shrink-0" />
                <span className="truncate">
                  {hdProgress.phase === 'init'
                    ? 'Открытие сессии Google Drive…'
                    : hdProgress.phase === 'finalizing'
                      ? 'Финализация архива и проверка…'
                      : hdProgress.phase === 'uploading'
                        ? `Отправка чанка 16 МБ · ${hdProgress.currentEntry}`
                        : `Запись на диск · ${hdProgress.currentEntry}`}
                </span>
              </span>
              <div className="flex items-center gap-3 shrink-0 font-mono text-[#F5A623]">
                <span>
                  {hdPct}% ({formatBytes(hdProgress.bytesDone)} / {formatBytes(hdProgress.totalBytes)})
                </span>
                <button
                  onClick={() => hdAbortRef.current?.abort()}
                  className="inline-flex items-center gap-1 px-2 py-1 rounded border border-red-500/40 text-red-300 hover:bg-red-950/40 cursor-pointer text-[11px]"
                >
                  <X className="w-3 h-3" />
                  Отмена
                </button>
              </div>
            </div>
            <div className="h-2.5 rounded-full bg-[#18202D] overflow-hidden">
              <div
                className="h-full bg-[#F5A623] transition-all duration-150"
                style={{ width: `${hdPct}%` }}
              />
            </div>
            <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] font-mono text-[#94A3B8]">
              <span>
                Файл {hdProgress.entryIndex} / {hdProgress.totalEntries}
              </span>
              <span>
                Скорость: {formatBytes(hdProgress.speedBytesPerSec)}/с · Осталось:{' '}
                {formatEta(hdProgress.etaSeconds)}
              </span>
            </div>
          </div>
        )}

        {hdUploadedFile && (
          <div className="mt-4 rounded-xl border border-emerald-500/40 bg-emerald-950/25 p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div className="text-xs text-emerald-100 space-y-0.5 min-w-0">
              <p className="font-semibold">
                Загружено на Google Drive: {hdUploadedFile.name} ({formatBytes(hdUploadedFile.size)})
              </p>
              <p className="text-emerald-200/80">
                Теперь ниже нажми «Открыть доступ по ссылке» напротив этого файла и пришли прямую ссылку.
              </p>
            </div>
            {hdUploadedFile.webViewLink && (
              <a
                href={hdUploadedFile.webViewLink}
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg bg-emerald-500/20 border border-emerald-500/40 text-xs font-semibold text-emerald-100 shrink-0"
              >
                <ExternalLink className="w-3.5 h-3.5" />
                Открыть в Drive
              </a>
            )}
          </div>
        )}
      </div>

      {!accessToken ? (
        <div className="rounded-2xl border border-[#263244] bg-[#111722] p-8 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-6">
          <div className="space-y-1.5 max-w-xl">
            <p className="text-base font-semibold text-[#F1F5F9]">
              Войди через Google, чтобы загрузить кэш на свой Google Диск
            </p>
            <p className="text-xs text-[#94A3B8] leading-relaxed">
              Приложение запрашивает доступ только к файлам, которые создаёт само (с вашего
              разрешения). Остальные файлы на вашем Google Диске недоступны.
            </p>
          </div>
          <button
            onClick={onSignIn}
            disabled={isSigningIn}
            className="inline-flex items-center gap-2.5 px-5 py-3 rounded-lg bg-[#FFFFFF] hover:bg-[#F3F4F6] text-[#1F1F1F] text-sm font-semibold border border-[#DADCE0] whitespace-nowrap cursor-pointer disabled:opacity-60 shrink-0"
          >
            {isSigningIn ? <Loader2 className="w-4 h-4 animate-spin" /> : <GoogleLogo />}
            Войти через Google
          </button>
        </div>
      ) : (
        <div className="space-y-6">
          {/* Upload dropzone + ready-made core cache action */}
          <div className="grid lg:grid-cols-12 gap-5">
            <div
              onDragOver={(e) => {
                e.preventDefault();
                setDragOver(true);
              }}
              onDragLeave={() => setDragOver(false)}
              onDrop={(e) => {
                e.preventDefault();
                setDragOver(false);
                const f = e.dataTransfer.files?.[0];
                if (f && !anyBusy) void uploadSingleFile(f);
              }}
              className={`lg:col-span-7 rounded-2xl border-2 border-dashed p-6 sm:p-8 flex flex-col items-center justify-center text-center transition-colors ${
                dragOver
                  ? 'border-[#F5A623] bg-[#F5A623]/10'
                  : 'border-[#2C3A4E] bg-[#111722]'
              }`}
            >
              <FolderUp className="w-9 h-9 text-[#F5A623] mb-3" />
              <p className="text-sm font-semibold text-[#F1F5F9]">
                Перетащи готовый архив кэша сюда или выбери на устройстве
              </p>
              <p className="text-xs text-[#94A3B8] mt-1">
                Любые архивы (.zip, .obb, .pak, .dat), включая многогигабайтные (чанки по 16 МБ) · {userEmail}
              </p>
              <input
                ref={inputRef}
                type="file"
                className="hidden"
                onChange={(e) => {
                  const f = e.target.files?.[0];
                  if (f) void uploadSingleFile(f);
                }}
              />
              <button
                onClick={() => inputRef.current?.click()}
                disabled={anyBusy}
                className="mt-4 inline-flex items-center gap-2 px-5 py-2.5 rounded-lg bg-[#1A2433] hover:bg-[#223044] border border-[#F5A623]/60 text-[#F1F5F9] text-xs font-bold cursor-pointer disabled:opacity-50"
              >
                <Upload className="w-4 h-4 text-[#F5A623]" />
                Выбрать файл и загрузить
              </button>
            </div>

            <div className="lg:col-span-5 rounded-2xl border border-[#222C3C] bg-[#111722] p-6 flex flex-col justify-between gap-4">
              <div className="space-y-3">
                <div className="inline-flex items-center gap-2 text-[#F5A623] text-xs font-semibold">
                  <Package className="w-4 h-4" />
                  Базовый пакет кэша (готовый файл на сайте)
                </div>

                <div className="rounded-xl border border-[#263244] bg-[#0C1016] p-3 space-y-2">
                  <div className="flex items-center justify-between gap-2 text-xs">
                    <span className="font-mono text-[#F1F5F9] truncate">SO2CaseSim_Cache.zip</span>
                    <span className="font-mono text-[#F5A623] shrink-0">27.2 МБ</span>
                  </div>
                  <p className="text-[11px] text-[#94A3B8] leading-relaxed">
                    52 файла (манифест v2.1.0 SHA-256): 13 OBJ-моделей, 13 WAV, 10 PNG, 12 JPG,
                    шейдеры GLSL (.vert/.frag) и C++-заголовок баллистики. Подходит для быстрого
                    теста вместе с HD-пакетом 1.4 ГБ.
                  </p>
                  <div className="flex flex-wrap gap-2">
                    <button
                      onClick={() => void handleUploadBundledCache('SO2CaseSim_Cache.zip')}
                      disabled={anyBusy}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-[#1A2433] hover:bg-[#223044] border border-[#F5A623]/60 text-[#F1F5F9] text-[11px] font-semibold cursor-pointer disabled:opacity-50"
                    >
                      <Upload className="w-3 h-3 text-[#F5A623]" />
                      В Drive
                    </button>
                    <a
                      href="/downloads/SO2CaseSim_Cache.zip"
                      download="SO2CaseSim_Cache.zip"
                      className="inline-flex items-center px-3 py-1.5 rounded-lg border border-[#263244] hover:border-[#3E4F69] text-[11px] text-[#CBD5E1]"
                    >
                      Скачать
                    </a>
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* Progress bar for regular file upload */}
          {uploadingName && (
            <div className="rounded-xl border border-[#3E3320] bg-[#141A23] p-4 space-y-2">
              <div className="flex items-center justify-between text-xs gap-3">
                <span className="font-medium text-[#F1F5F9] truncate inline-flex items-center gap-2">
                  <Loader2 className="w-3.5 h-3.5 text-[#F5A623] animate-spin shrink-0" />
                  Загрузка {uploadingName}…
                </span>
                <span className="font-mono text-[#F5A623] shrink-0">
                  {uploadProgress}% ({formatBytes(uploadLoaded)} / {formatBytes(uploadTotal)})
                </span>
              </div>
              <div className="h-2 rounded-full bg-[#0C1016] overflow-hidden">
                <div
                  className="h-full bg-[#F5A623] transition-all duration-150"
                  style={{ width: `${uploadProgress}%` }}
                />
              </div>
            </div>
          )}

          {uploadError && (
            <div className="rounded-xl border border-red-500/40 bg-red-950/30 px-4 py-3 text-xs text-red-200">
              {uploadError}
            </div>
          )}

          {/* Live Drive file list */}
          <div className="rounded-2xl border border-[#222C3C] bg-[#111722] overflow-hidden">
            <div className="px-5 py-3.5 border-b border-[#1E2736] flex items-center justify-between">
              <p className="text-sm font-semibold text-[#F1F5F9]">Загруженные файлы в Google Drive</p>
              <span className="font-mono text-xs text-[#94A3B8]">{files.length} шт.</span>
            </div>

            {loadingList ? (
              <div className="p-5 space-y-3">
                {[0, 1].map((i) => (
                  <div key={i} className="h-14 rounded-lg bg-[#18202D] animate-pulse" />
                ))}
              </div>
            ) : listError ? (
              <div className="p-6 text-xs text-red-300">{listError}</div>
            ) : files.length === 0 ? (
              <div className="p-8 text-center text-sm text-[#94A3B8]">
                Файлы кэша ещё не загружены. Выбери архив выше или отправь готовый{' '}
                <span className="text-[#CBD5E1] font-mono">SO2CaseSim_Cache.zip</span>.
              </div>
            ) : (
              <ul className="divide-y divide-[#1E2736]">
                {files.map((file) => {
                  const directUrl = getDirectDownloadUrl(file.id);
                  return (
                    <li
                      key={file.id}
                      className="p-4 sm:px-5 flex flex-col lg:flex-row lg:items-center justify-between gap-4"
                    >
                      <div className="min-w-0 space-y-1">
                        <p className="text-sm font-semibold text-[#F1F5F9] truncate">{file.name}</p>
                        <p className="font-mono text-xs text-[#94A3B8]">
                          {formatBytes(file.size)} · ID {file.id} ·{' '}
                          {file.shared ? 'доступ по ссылке открыт' : 'приватный файл'}
                        </p>
                        {file.shared && (
                          <div className="flex items-center gap-2 pt-1 max-w-xl">
                            <input
                              type="text"
                              readOnly
                              value={directUrl}
                              className="flex-1 min-w-0 px-2.5 py-1.5 rounded bg-[#0C1016] border border-[#263244] font-mono text-[11px] text-[#FDE68A]"
                            />
                            <button
                              onClick={() => copyLink(directUrl, 'Прямая ссылка для APK')}
                              className="px-2.5 py-1.5 rounded bg-[#F5A623] hover:bg-[#FFB840] text-[#0C1016] text-[11px] font-bold inline-flex items-center gap-1 cursor-pointer whitespace-nowrap"
                            >
                              <Copy className="w-3 h-3" />
                              Копировать
                            </button>
                          </div>
                        )}
                      </div>

                      <div className="flex flex-wrap items-center gap-2 shrink-0">
                        {!file.shared ? (
                          <button
                            onClick={() => setConfirmAction({ type: 'share', file })}
                            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-[#1A2433] hover:bg-[#243247] border border-[#F5A623]/60 text-xs font-semibold text-[#F1F5F9] cursor-pointer"
                          >
                            <Link2 className="w-3.5 h-3.5 text-[#F5A623]" />
                            Открыть доступ по ссылке
                          </button>
                        ) : (
                          <button
                            onClick={() => copyLink(directUrl, 'Прямая ссылка для APK')}
                            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg border border-[#2C3A4E] text-xs text-[#CBD5E1] hover:border-[#F5A623] cursor-pointer"
                          >
                            <Copy className="w-3.5 h-3.5" />
                            Ссылка APK
                          </button>
                        )}

                        {file.webViewLink && (
                          <a
                            href={file.webViewLink}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg border border-[#2C3A4E] text-xs text-[#CBD5E1] hover:text-[#F1F5F9]"
                          >
                            <ExternalLink className="w-3.5 h-3.5" />
                            Drive
                          </a>
                        )}

                        <button
                          onClick={() => setConfirmAction({ type: 'delete', file })}
                          title="Удалить с Google Drive"
                          className="p-2 rounded-lg border border-[#2C3A4E] text-[#94A3B8] hover:text-red-400 hover:border-red-500/50 cursor-pointer"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}
          </div>
        </div>
      )}

      {/* Explicit confirmation dialog for mutating / destructive Drive actions */}
      {confirmAction && (
        <div
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-sm flex items-center justify-center p-4"
          onClick={() => !actionBusy && setConfirmAction(null)}
        >
          <div
            className="w-full max-w-md rounded-2xl border border-[#2C3A4E] bg-[#111722] p-6 space-y-4 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <h3
              className="text-2xl font-bold text-[#F1F5F9]"
              style={{ fontFamily: 'var(--font-display)' }}
            >
              {confirmAction.type === 'share'
                ? 'ОТКРЫТЬ ДОСТУП ПО ССЫЛКЕ?'
                : 'УДАЛИТЬ ФАЙЛ ИЗ GOOGLE DRIVE?'}
            </h3>
            <p className="text-sm text-[#CBD5E1] leading-relaxed">
              {confirmAction.type === 'share' ? (
                <>
                  Файл <span className="font-mono text-[#F5A623]">{confirmAction.file.name}</span>{' '}
                  станет доступен для скачивания любому пользователю (и приложению Android) по
                  прямой ссылке.
                </>
              ) : (
                <>
                  Вы действительно хотите удалить{' '}
                  <span className="font-mono text-red-300">{confirmAction.file.name}</span> с вашего
                  Google Диска? Это действие нельзя отменить.
                </>
              )}
            </p>
            <div className="flex items-center justify-end gap-2.5 pt-2">
              <button
                onClick={() => setConfirmAction(null)}
                disabled={actionBusy}
                className="px-4 py-2 rounded-lg border border-[#2C3A4E] text-xs font-medium text-[#CBD5E1] hover:text-[#F1F5F9] cursor-pointer disabled:opacity-50"
              >
                Отмена
              </button>
              <button
                onClick={() => void executeConfirmedAction()}
                disabled={actionBusy}
                className={`px-4 py-2 rounded-lg text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer disabled:opacity-50 ${
                  confirmAction.type === 'share'
                    ? 'bg-[#F5A623] hover:bg-[#FFB840] text-[#0C1016]'
                    : 'bg-red-600 hover:bg-red-500 text-white'
                }`}
              >
                {actionBusy && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                {confirmAction.type === 'share' ? 'Открыть доступ' : 'Удалить'}
              </button>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}

function GoogleLogo() {
  return (
    <svg width="16" height="16" viewBox="0 0 48 48" aria-hidden="true">
      <path
        fill="#EA4335"
        d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"
      />
      <path
        fill="#4285F4"
        d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"
      />
      <path
        fill="#FBBC05"
        d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"
      />
      <path
        fill="#34A853"
        d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"
      />
    </svg>
  );
}
