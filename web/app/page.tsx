"use client";

import { useEffect, useRef, useState } from "react";

type SubtitleCue = { id: string; text: string; start: number; end: number };
type AudioClip = { id: string; name: string; url: string; duration: number; start: number; trimStart: number; trimEnd: number; volume: number };

type SavedProject = {
  id: string;
  name: string;
  size: number;
  type: string;
  duration: number;
  width: number;
  height: number;
  savedAt: number;
  subtitles?: SubtitleCue[];
  audioClips?: { name: string; duration: number; start: number; trimStart: number; trimEnd: number; volume: number }[];
};

function toSrtTime(seconds: number) {
  const safe = Math.max(0, seconds);
  const hours = Math.floor(safe / 3600);
  const minutes = Math.floor((safe % 3600) / 60);
  const wholeSeconds = Math.floor(safe % 60);
  const milliseconds = Math.floor((safe - Math.floor(safe)) * 1000);
  return [hours, minutes, wholeSeconds].map((part) => String(part).padStart(2, "0")).join(":")
    + "," + String(milliseconds).padStart(3, "0");
}

function formatClock(seconds: number) {
  if (!Number.isFinite(seconds) || seconds <= 0) return "00:00";
  const total = Math.floor(seconds);
  const hours = Math.floor(total / 3600);
  const minutes = Math.floor((total % 3600) / 60);
  const secs = total % 60;
  return hours > 0
    ? [hours, minutes, secs].map((part) => String(part).padStart(2, "0")).join(":")
    : [minutes, secs].map((part) => String(part).padStart(2, "0")).join(":");
}

function TimelineTrack({
  title,
  tone,
  blocks,
}: {
  title: string;
  tone: "video" | "original" | "voice" | "subtitles";
  blocks: { start: number; width: number }[];
}) {
  return (
    <div className="track-row">
      <span className="track-title">{title}</span>
      <div className="track-lane">
        {blocks.map((block, index) => (
          <span
            className={"track-block track-" + tone}
            key={index}
            style={{ left: block.start + "%", width: block.width + "%" }}
          />
        ))}
      </div>
    </div>
  );
}

export default function HomePage() {
  const [video, setVideo] = useState<File | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [duration, setDuration] = useState(0);
  const [dimensions, setDimensions] = useState({ width: 0, height: 0 });
  const [projects, setProjects] = useState<SavedProject[]>([]);
  const [notice, setNotice] = useState("");
  const videoElement = useRef<HTMLVideoElement>(null);
  const [playhead, setPlayhead] = useState(0);
  const [subtitles, setSubtitles] = useState<SubtitleCue[]>([]);
  const [audioClips, setAudioClips] = useState<AudioClip[]>([]);
  const [originalVolume, setOriginalVolume] = useState(1);
  const [isExportingMix, setIsExportingMix] = useState(false);
  const [isExportingVideo, setIsExportingVideo] = useState(false);
  const audioRefs = useRef<Record<string, HTMLAudioElement | null>>({});

  useEffect(() => {
    try {
      const stored = localStorage.getItem("solrac-doblaje-projects");
      if (stored) setProjects(JSON.parse(stored) as SavedProject[]);
    } catch {
      setProjects([]);
    }
  }, []);

  useEffect(() => {
    if (!video) {
      setPreviewUrl(null);
      setDuration(0);
      setPlayhead(0);
      setDimensions({ width: 0, height: 0 });
      return;
    }
    const url = URL.createObjectURL(video);
    setPreviewUrl(url);
    return () => URL.revokeObjectURL(url);
  }, [video]);

  function syncAudioPlayback(time: number, playing: boolean) {
    audioClips.forEach((clip) => {
      const element = audioRefs.current[clip.id];
      if (!element) return;
      const localTime = time - clip.start;
      const sourceTime = clip.trimStart + localTime;
      const usableDuration = clip.trimEnd - clip.trimStart;
      element.volume = clip.volume;
      if (playing && localTime >= 0 && localTime < usableDuration) {
        if (Math.abs(element.currentTime - sourceTime) > 0.35) element.currentTime = sourceTime;
        if (element.paused) void element.play().catch(() => undefined);
      } else if (!element.paused) {
        element.pause();
      }
    });
  }

  function addAudioFiles(files: FileList | null) {
    if (!files) return;
    Array.from(files).forEach((file) => {
      const url = URL.createObjectURL(file);
      const probe = new Audio(url);
      probe.onloadedmetadata = () => {
        const clip: AudioClip = {
          id: "audio-" + Date.now() + "-" + Math.random().toString(36).slice(2),
          name: file.name,
          url,
          duration: Number.isFinite(probe.duration) ? probe.duration : 0,
          start: playhead,
          trimStart: 0,
          trimEnd: Number.isFinite(probe.duration) ? probe.duration : 0,
          volume: 1,
        };
        setAudioClips((items) => [...items, clip]);
        probe.src = "";
      };
      probe.onerror = () => URL.revokeObjectURL(url);
    });
  }


  async function exportAudioMix() {
    if (isExportingMix) return;
    setIsExportingMix(true);
    setNotice("Preparando mezcla local…");
    let decodeContext: AudioContext | null = null;
    try {
      const sampleRate = 44100;
      const mixDuration = Math.max(duration, ...audioClips.map((clip) => clip.start + clip.trimEnd - clip.trimStart), 0.1);
      if (mixDuration > 15 * 60) {
        throw new Error("La mezcla supera el límite seguro de 15 minutos para exportación WAV en el navegador.");
      }
      if (typeof OfflineAudioContext === "undefined" || typeof AudioContext === "undefined") {
        throw new Error("Este navegador no admite la mezcla de audio local.");
      }
      const offline = new OfflineAudioContext(2, Math.ceil(mixDuration * sampleRate), sampleRate);
      decodeContext = new AudioContext();
      const tracks: { buffer: AudioBuffer; start: number; trimStart: number; trimEnd: number; volume: number }[] = [];

      for (const clip of audioClips) {
        const response = await fetch(clip.url);
        const buffer = await decodeContext.decodeAudioData(await response.arrayBuffer());
        tracks.push({ buffer, start: clip.start, trimStart: clip.trimStart, trimEnd: clip.trimEnd, volume: clip.volume });
      }

      if (video) {
        try {
          const buffer = await decodeContext.decodeAudioData(await video.arrayBuffer());
          tracks.push({ buffer, start: 0, trimStart: 0, trimEnd: Math.min(buffer.duration, mixDuration), volume: originalVolume });
        } catch {
          setNotice("No se pudo extraer el audio original; se exportarán las voces importadas.");
        }
      }

      tracks.forEach((track) => {
        const source = offline.createBufferSource();
        const gain = offline.createGain();
        source.buffer = track.buffer;
        gain.gain.value = track.volume;
        source.connect(gain);
        gain.connect(offline.destination);
        const end = Math.min(track.trimEnd, track.buffer.duration);
        if (end > track.trimStart) source.start(track.start, track.trimStart, end - track.trimStart);
      });

      const rendered = await offline.startRendering();
      const wav = new ArrayBuffer(44 + rendered.length * 4);
      const view = new DataView(wav);
      const writeText = (offset: number, value: string) => {
        for (let i = 0; i < value.length; i++) view.setUint8(offset + i, value.charCodeAt(i));
      };
      writeText(0, "RIFF");
      view.setUint32(4, 36 + rendered.length * 4, true);
      writeText(8, "WAVE");
      writeText(12, "fmt ");
      view.setUint32(16, 16, true);
      view.setUint16(20, 1, true);
      view.setUint16(22, 2, true);
      view.setUint32(24, sampleRate, true);
      view.setUint32(28, sampleRate * 4, true);
      view.setUint16(32, 4, true);
      view.setUint16(34, 16, true);
      writeText(36, "data");
      view.setUint32(40, rendered.length * 4, true);
      const left = rendered.getChannelData(0);
      const right = rendered.getChannelData(1);
      let offset = 44;
      for (let i = 0; i < rendered.length; i++) {
        for (const sampleValue of [left[i], right[i]]) {
          const sample = Math.max(-1, Math.min(1, sampleValue));
          view.setInt16(offset, sample < 0 ? sample * 32768 : sample * 32767, true);
          offset += 2;
        }
      }
      const url = URL.createObjectURL(new Blob([wav], { type: "audio/wav" }));
      const link = document.createElement("a");
      link.href = url;
      link.download = "solrac-doblaje-mezcla.wav";
      link.click();
      URL.revokeObjectURL(url);
      setNotice("Mezcla WAV exportada correctamente.");
    } catch (error) {
      setNotice(error instanceof Error ? error.message : "No se pudo exportar la mezcla.");
    } finally {
      if (decodeContext && decodeContext.state !== "closed") {
        await decodeContext.close().catch(() => undefined);
      }
      setIsExportingMix(false);
    }
  }

  async function exportVideoFile() {
    const element = videoElement.current;
    if (!element || !video || !duration) {
      setNotice("Selecciona un vídeo válido antes de exportar.");
      return;
    }
    if (duration > 5 * 60) {
      setNotice("La exportación de vídeo local está limitada a 5 minutos para controlar memoria y tiempo de procesamiento.");
      return;
    }
    const capture = element as HTMLVideoElement & { captureStream?: () => MediaStream; mozCaptureStream?: () => MediaStream };
    const captureVideo = capture.captureStream ?? capture.mozCaptureStream;
    if (!captureVideo || typeof MediaRecorder === "undefined") {
      setNotice("Este navegador no admite la captura local necesaria para exportar vídeo.");
      return;
    }

    setIsExportingVideo(true);
    setNotice("Preparando exportación audiovisual local…");
    const canvas = document.createElement("canvas");
    canvas.width = Math.max(2, element.videoWidth || dimensions.width || 1280);
    canvas.height = Math.max(2, element.videoHeight || dimensions.height || 720);
    const context = canvas.getContext("2d");
    if (!context) {
      setIsExportingVideo(false);
      setNotice("No se pudo iniciar el lienzo de exportación.");
      return;
    }

    const audioContext = new AudioContext();
    const destination = audioContext.createMediaStreamDestination();
    const canvasStream = canvas.captureStream(30);
    const combined = new MediaStream([
      ...canvasStream.getVideoTracks(),
      ...destination.stream.getAudioTracks(),
    ]);
    const clipElements: HTMLAudioElement[] = [];
    const clipTimers: number[] = [];
    let animationFrame = 0;
    let recorder: MediaRecorder | null = null;
    const previousTime = element.currentTime;
    const previousMuted = element.muted;
    const wasPlaying = !element.paused;
    const previousVolume = element.volume;
    const drawFrame = () => {
      if (element.readyState >= 2) {
        context.drawImage(element, 0, 0, canvas.width, canvas.height);
        const visible = subtitles.filter((cue) => element.currentTime >= cue.start && element.currentTime <= cue.end && cue.text.trim());
        if (visible.length) {
          const cue = visible[0];
          const fontSize = Math.max(18, Math.round(canvas.width * 0.035));
          context.font = `600 ${fontSize}px Arial`;
          context.textAlign = "center";
          context.textBaseline = "bottom";
          const lines = cue.text.match(/.{1,52}(?:\\s|$)/g) ?? [cue.text];
          const lineHeight = fontSize * 1.25;
          const totalHeight = lines.length * lineHeight;
          context.fillStyle = "rgba(0,0,0,0.72)";
          context.fillRect(0, canvas.height - totalHeight - fontSize * 1.2, canvas.width, totalHeight + fontSize * 1.2);
          context.fillStyle = "#ffffff";
          lines.forEach((line, index) => context.fillText(line.trim(), canvas.width / 2, canvas.height - fontSize * 0.55 - (lines.length - index - 1) * lineHeight, canvas.width * 0.9));
        }
      }
      animationFrame = requestAnimationFrame(drawFrame);
    };

    try {
      const videoStream = captureVideo.call(element);
      const videoAudioTracks = videoStream.getAudioTracks();
      if (videoAudioTracks.length) {
        const source = audioContext.createMediaStreamSource(new MediaStream(videoAudioTracks));
        source.connect(destination);
      }
      for (const clip of audioClips) {
        const audio = new Audio(clip.url);
        audio.preload = "auto";
        audio.volume = 1;
        const source = audioContext.createMediaElementSource(audio);
        const gain = audioContext.createGain();
        gain.gain.value = clip.volume;
        source.connect(gain);
        gain.connect(destination);
        audio.currentTime = clip.trimStart;
        clipElements.push(audio);
      }

      const mp4Type = "video/mp4;codecs=avc1.42E01E,mp4a.40.2";
      const webmType = "video/webm;codecs=vp9,opus";
      const mimeType = MediaRecorder.isTypeSupported(mp4Type) ? mp4Type
        : MediaRecorder.isTypeSupported(webmType) ? webmType
        : MediaRecorder.isTypeSupported("video/webm") ? "video/webm" : "";
      if (!mimeType) throw new Error("No hay un formato MP4 o WebM compatible con MediaRecorder en este navegador.");

      const chunks: BlobPart[] = [];
      recorder = new MediaRecorder(combined, mimeType ? { mimeType } : undefined);
      const recording = new Promise<Blob>((resolve, reject) => {
        recorder!.ondataavailable = (event) => { if (event.data.size) chunks.push(event.data); };
        recorder!.onstop = () => resolve(new Blob(chunks, { type: recorder!.mimeType || "video/webm" }));
        recorder!.onerror = () => reject(new Error("Falló la grabación del vídeo."));
      });

      element.pause();
      element.currentTime = 0;
      element.muted = true;
      await audioContext.resume();
      await new Promise<void>((resolve) => {
        if (element.readyState >= 2) resolve();
        else element.addEventListener("canplay", () => resolve(), { once: true });
      });
      drawFrame();
      recorder.start(250);
      await element.play();
      clipElements.forEach((audio, index) => {
        const clip = audioClips[index];
        const timer = window.setTimeout(() => {
          audio.currentTime = clip.trimStart;
          void audio.play().catch(() => undefined);
          const remaining = Math.max(0, clip.trimEnd - clip.trimStart);
          window.setTimeout(() => audio.pause(), remaining * 1000);
        }, clip.start * 1000);
        clipTimers.push(timer);
      });

      await new Promise<void>((resolve) => {
        const finish = () => resolve();
        if (element.ended) finish();
        else element.addEventListener("ended", finish, { once: true });
        window.setTimeout(finish, Math.max(duration, ...audioClips.map((clip) => clip.start + clip.trimEnd - clip.trimStart)) * 1000 + 300);
      });
      if (recorder.state !== "inactive") recorder.stop();
      const blob = await recording;
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      const extension = blob.type.includes("mp4") ? "mp4" : "webm";
      link.download = `solrac-doblaje-exportacion.${extension}`;
      link.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 30000);
      setNotice(extension === "mp4"
        ? "Vídeo MP4 exportado localmente con audio y subtítulos."
        : "Vídeo WebM exportado localmente con audio y subtítulos. Este navegador no ofrece codificación MP4.");
    } catch (error) {
      if (recorder && recorder.state !== "inactive") recorder.stop();
      setNotice(error instanceof Error ? error.message : "No se pudo exportar el vídeo.");
    } finally {
      cancelAnimationFrame(animationFrame);
      clipTimers.forEach((timer) => window.clearTimeout(timer));
      clipElements.forEach((audio) => { audio.pause(); audio.src = ""; });
      element.pause();
      element.muted = previousMuted;
      element.volume = previousVolume;
      element.currentTime = Math.min(previousTime, duration);
      if (wasPlaying) void element.play().catch(() => undefined);
      canvasStream.getTracks().forEach((track) => track.stop());
      combined.getTracks().forEach((track) => track.stop());
      await audioContext.close().catch(() => undefined);
      setIsExportingVideo(false);
    }
  }

  function saveProject() {
    if (!video) return;
    const project: SavedProject = {
      id: `${video.name}-${video.size}-${video.lastModified}`,
      name: video.name,
      size: video.size,
      type: video.type || "Vídeo",
      duration,
      width: dimensions.width,
      height: dimensions.height,
      savedAt: Date.now(),
      subtitles,
      audioClips: audioClips.map(({ name, duration, start, trimStart, trimEnd, volume }) => ({ name, duration, start, trimStart, trimEnd, volume })),
    };
    const next = [project, ...projects.filter((item) => item.id !== project.id)];
    setProjects(next);
    localStorage.setItem("solrac-doblaje-projects", JSON.stringify(next));
    setNotice("Proyecto guardado en este navegador.");
  }

  function removeProject(id: string) {
    const next = projects.filter((project) => project.id !== id);
    setProjects(next);
    localStorage.setItem("solrac-doblaje-projects", JSON.stringify(next));
  }

  const steps = [
    ["01", "Importar", "Selecciona un vídeo local."],
    ["02", "Traducir", "Prepara los diálogos en otro idioma."],
    ["03", "Doblar", "Genera voces sintéticas."],
    ["04", "Sincronizar", "Ajusta el audio y la imagen."]
  ];

  return (
    <main className="shell">
      <header className="topbar">
        <a className="brand" href="/">SOLRAC <span>DOBLAJE AI</span></a>
        <span className="local-badge">● Procesamiento local</span>
      </header>

      <section className="hero">
        <p className="eyebrow">ESTUDIO AUDIOVISUAL CON IA</p>
        <h1>Tu vídeo.<br /><span>Tu idioma.</span></h1>
        <p className="intro">
          Prepara transcripciones, traducciones y doblajes con voces sintéticas.
          La selección y vista previa se realizan directamente en tu navegador.
        </p>
        <label className="primary upload-button">
          <input
            type="file"
            accept="video/*"
            onChange={(event) => {
              setVideo(event.target.files?.[0] ?? null);
              setNotice("");
            }}
          />
          {video ? "Elegir otro vídeo" : "Seleccionar vídeo"}
        </label>
      </section>

      {video && previewUrl && (
        <section className="preview-panel">
          <div className="preview-heading">
            <div>
              <p className="eyebrow">VÍDEO SELECCIONADO</p>
              <h2>{video.name}</h2>
              <p className="file-meta">
                {(video.size / (1024 * 1024)).toFixed(1)} MB · {video.type || "Formato de vídeo"}
              </p>
            </div>
            <button className="clear-button" onClick={() => setVideo(null)} type="button">
              Quitar
            </button>
          </div>
          <video
            ref={videoElement}
            className="video-preview"
            src={previewUrl}
            controls
            playsInline
            onVolumeChange={(event) => setOriginalVolume(event.currentTarget.volume)}
            onTimeUpdate={(event) => {
              const time = event.currentTarget.currentTime;
              setPlayhead(time);
              syncAudioPlayback(time, !event.currentTarget.paused);
            }}
            onPlay={(event) => syncAudioPlayback(event.currentTarget.currentTime, true)}
            onPause={(event) => syncAudioPlayback(event.currentTarget.currentTime, false)}
            onLoadedMetadata={(event) => {
              const element = event.currentTarget;
              setDuration(Number.isFinite(element.duration) ? element.duration : 0);
              setDimensions({ width: element.videoWidth, height: element.videoHeight });
            }}
          />
          <p className="file-meta">
            Duración: {duration ? new Date(duration * 1000).toISOString().slice(11, 19) : "Leyendo…"}
            {" · "}Resolución: {dimensions.width && dimensions.height ? `${dimensions.width} × ${dimensions.height}` : "Leyendo…"}
          </p>
          <section className="timeline-panel" aria-label="Editor de línea de tiempo">
            <div className="timeline-heading">
              <div>
                <p className="eyebrow">EDITOR MULTIPISTA</p>
                <h2>Línea de tiempo</h2>
              </div>
              <span className="timeline-clock">
                {formatClock(playhead)} / {formatClock(duration)}
              </span>
            </div>
            <input
              className="timeline-scrubber"
              type="range"
              min={0}
              max={Math.max(duration, 0.1)}
              step={0.05}
              value={Math.min(playhead, duration || 0)}
              onChange={(event) => {
                const next = Number(event.target.value);
                setPlayhead(next);
                if (videoElement.current) videoElement.current.currentTime = next;
              }}
              aria-label="Posición de reproducción"
            />
            <div className="timeline-ruler">
              <span>00:00</span><span>{formatClock(duration / 2)}</span><span>{formatClock(duration)}</span>
            </div>
            <div className="track-list">
              <TimelineTrack title="Vídeo" tone="video" blocks={[{ start: 0, width: 100 }]} />
              <TimelineTrack title="Audio original" tone="original" blocks={[{ start: 0, width: 100 }]} />
              <TimelineTrack
                title="Voces dobladas"
                tone="voice"
                blocks={audioClips.map((clip) => ({
                  start: duration > 0 ? (clip.start / duration) * 100 : 0,
                  width: duration > 0 ? Math.max(1, (clip.duration / duration) * 100) : 5,
                }))}
              />
              <div className="track-row">
                <span className="track-title">Subtítulos</span>
                <div className="track-lane">
                  {subtitles.map((cue) => (
                    <button
                      className="track-block track-subtitles"
                      key={cue.id}
                      type="button"
                      title={cue.text || "Subtítulo sin texto"}
                      style={{
                        left: (duration > 0 ? (cue.start / duration) * 100 : 0) + "%",
                        width: (duration > 0 ? Math.max(1, ((cue.end - cue.start) / duration) * 100) : 8) + "%",
                      }}
                      onClick={() => {
                        setPlayhead(cue.start);
                        if (videoElement.current) videoElement.current.currentTime = cue.start;
                      }}
                    />
                  ))}
                </div>
              </div>
            </div>
            <div className="audio-mixer">
              <div className="subtitle-editor-heading">
                <h3>Mezclador de audio</h3>
                <button className="primary" type="button" onClick={() => void exportVideoFile()} disabled={isExportingVideo || !video}>
                  {isExportingVideo ? "Exportando vídeo…" : "Exportar vídeo MP4 / WebM"}
                </button>
                <button className="primary" type="button" onClick={() => void exportAudioMix()} disabled={isExportingMix || (!audioClips.length && !video)}>
                  {isExportingMix ? "Mezclando…" : "Exportar mezcla WAV"}
                </button>
              </div>
              <label className="mixer-volume">
                Volumen del audio original · {Math.round(originalVolume * 100)}%
                <input type="range" min={0} max={1} step={0.01} value={originalVolume}
                  onChange={(event) => {
                    const value = Number(event.target.value);
                    setOriginalVolume(value);
                    if (videoElement.current) videoElement.current.volume = value;
                  }} />
              </label>
              <p className="privacy-note">La mezcla se procesa localmente en el navegador. Exporta un WAV estéreo sin subir tus archivos.</p>
            </div>
            <div className="audio-editor">
              <div className="subtitle-editor-heading">
                <h3>Segmentos de audio y voces</h3>
                <label className="clear-button audio-import">
                  + Importar audio
                  <input type="file" accept="audio/*" multiple onChange={(event) => {
                    addAudioFiles(event.target.files);
                    event.currentTarget.value = "";
                  }} />
                </label>
              </div>
              {audioClips.length === 0 ? (
                <p className="privacy-note">Importa archivos de voz o audio. Se colocarán en la posición actual del vídeo.</p>
              ) : audioClips.map((clip) => (
                <div className="audio-clip-card" key={clip.id}>
                  <div className="audio-clip-title">
                    <strong>{clip.name}</strong>
                    <span>{formatClock(clip.trimEnd - clip.trimStart)} / {formatClock(clip.duration)}</span>
                  </div>
                  <label className="mixer-volume">
                    Volumen de este segmento · {Math.round(clip.volume * 100)}%
                    <input type="range" min={0} max={1} step={0.01} value={clip.volume}
                      onChange={(event) => {
                        const value = Number(event.target.value);
                        setAudioClips((items) => items.map((item) => item.id === clip.id ? { ...item, volume: value } : item));
                        const audio = audioRefs.current[clip.id];
                        if (audio) audio.volume = value;
                      }} />
                  </label>
                  <div className="audio-trim-controls">
                    <label>Recorte inicial · {clip.trimStart.toFixed(2)} s
                      <input type="range" min={0} max={Math.max(0, clip.trimEnd - 0.1)} step={0.05}
                        value={clip.trimStart}
                        onChange={(event) => setAudioClips((items) => items.map((item) => item.id === clip.id
                          ? { ...item, trimStart: Math.min(Number(event.target.value), item.trimEnd - 0.1) } : item))} />
                    </label>
                    <label>Recorte final · {clip.trimEnd.toFixed(2)} s
                      <input type="range" min={Math.min(clip.duration, clip.trimStart + 0.1)} max={clip.duration} step={0.05}
                        value={clip.trimEnd}
                        onChange={(event) => setAudioClips((items) => items.map((item) => item.id === clip.id
                          ? { ...item, trimEnd: Math.max(Number(event.target.value), item.trimStart + 0.1) } : item))} />
                    </label>
                  </div>
                  <div className="cue-times">
                    <label>Inicio en vídeo (s)
                      <input type="number" min={0} max={duration || undefined} step={0.1}
                        value={clip.start}
                        onChange={(event) => {
                          const value = Math.max(0, Math.min(Number(event.target.value) || 0, duration || Number.MAX_SAFE_INTEGER));
                          setAudioClips((items) => items.map((item) => item.id === clip.id ? { ...item, start: value } : item));
                          const videoTime = videoElement.current?.currentTime ?? playhead;
                          syncAudioPlayback(videoTime, Boolean(videoElement.current && !videoElement.current.paused));
                        }} />
                    </label>
                    <button className="clear-button" type="button" onClick={() => {
                      const audio = audioRefs.current[clip.id];
                      if (audio) { audio.pause(); audio.currentTime = clip.trimStart; }
                    }}>Reiniciar audio</button>
                    <button className="clear-button" type="button" onClick={() => {
                      const audio = audioRefs.current[clip.id];
                      if (audio) { audio.pause(); audio.currentTime = clip.trimStart; }
                      URL.revokeObjectURL(clip.url);
                      delete audioRefs.current[clip.id];
                      setAudioClips((items) => items.filter((item) => item.id !== clip.id));
                    }}>Eliminar</button>
                  </div>
                  <audio
                    ref={(element) => { audioRefs.current[clip.id] = element; }}
                    src={clip.url}
                    preload="auto"
                    className="audio-hidden"
                    onTimeUpdate={(event) => {
                      if (event.currentTarget.currentTime >= clip.trimEnd) {
                        event.currentTarget.pause();
                        event.currentTarget.currentTime = clip.trimStart;
                      }
                    }}
                  />
                  <button className="clear-button" type="button" onClick={() => {
                    const audio = audioRefs.current[clip.id];
                    if (!audio) return;
                    audio.currentTime = clip.trimStart;
                    void audio.play().catch(() => undefined);
                  }}>Escuchar segmento</button>
                </div>
              ))}
              <p className="privacy-note">Los segmentos se reproducen al avanzar el vídeo cuando su posición está dentro del clip. Puedes recortar el inicio y el final sin alterar el archivo original. El historial guarda los ajustes, pero los archivos de audio siguen siendo temporales de esta sesión.</p>
            </div>
            <div className="subtitle-editor">
              <div className="subtitle-editor-heading">
                <h3>Editor de subtítulos</h3>
                {subtitles.length > 0 && (
                  <button
                    className="clear-button"
                    type="button"
                    onClick={() => {
                      const sorted = [...subtitles].sort((a, b) => a.start - b.start);
                      const srt = sorted.map((cue, index) =>
                        (index + 1) + "\n" + toSrtTime(cue.start) + " --> " + toSrtTime(cue.end)
                        + "\n" + cue.text + "\n"
                      ).join("\n");
                      const blob = new Blob([srt], { type: "text/srt;charset=utf-8" });
                      const url = URL.createObjectURL(blob);
                      const anchor = document.createElement("a");
                      anchor.href = url;
                      anchor.download = "solrac-doblaje-subtitulos.srt";
                      anchor.click();
                      URL.revokeObjectURL(url);
                    }}
                  >
                    Exportar .SRT
                  </button>
                )}
                <button
                  className="clear-button"
                  type="button"
                  onClick={() => {
                    const start = Math.max(0, Math.min(playhead, Math.max(0, duration - 1)));
                    const end = Math.min(duration || start + 3, start + 3);
                    setSubtitles((items) => [...items, {
                      id: "cue-" + Date.now() + "-" + items.length,
                      text: "",
                      start,
                      end: Math.max(start + 0.1, end),
                    }]);
                  }}
                >
                  + Añadir subtítulo
                </button>
              </div>
              {subtitles.length === 0 ? (
                <p className="privacy-note">Coloca el cabezal donde debe comenzar el diálogo y añade un subtítulo.</p>
              ) : subtitles.map((cue) => (
                <div className="subtitle-cue" key={cue.id}>
                  <textarea
                    value={cue.text}
                    placeholder="Escribe aquí el diálogo..."
                    rows={2}
                    onChange={(event) => setSubtitles((items) => items.map((item) =>
                      item.id === cue.id ? { ...item, text: event.target.value } : item
                    ))}
                  />
                  <div className="cue-times">
                    <label>Inicio (s)
                      <input type="number" min={0} max={duration || undefined} step={0.1}
                        value={cue.start}
                        onChange={(event) => {
                          const value = Math.max(0, Math.min(Number(event.target.value) || 0, cue.end - 0.1));
                          setSubtitles((items) => items.map((item) => item.id === cue.id ? { ...item, start: value } : item));
                        }} />
                    </label>
                    <label>Final (s)
                      <input type="number" min={cue.start + 0.1} max={duration || undefined} step={0.1}
                        value={cue.end}
                        onChange={(event) => {
                          const value = Math.max(cue.start + 0.1, Math.min(Number(event.target.value) || cue.start + 0.1, duration || Number.MAX_SAFE_INTEGER));
                          setSubtitles((items) => items.map((item) => item.id === cue.id ? { ...item, end: value } : item));
                        }} />
                    </label>
                    <button className="clear-button" type="button" onClick={() => setSubtitles((items) => items.filter((item) => item.id !== cue.id))}>Eliminar</button>
                    <button className="clear-button" type="button" onClick={() => {
                      setPlayhead(cue.start);
                      if (videoElement.current) videoElement.current.currentTime = cue.start;
                    }}>Ir al inicio</button>
                  </div>
                </div>
              ))}
            </div>
            <p className="privacy-note">
              Los subtítulos ya se pueden crear, editar y ubicar en el tiempo. Las pistas de doblaje todavía esperan sus archivos de audio.
            </p>
          </section>
          <button className="primary" type="button" onClick={saveProject}>Guardar proyecto</button>
          {notice && <p className="privacy-note">{notice}</p>}
          <p className="privacy-note">
            El vídeo permanece en esta sesión. El historial guarda solo sus datos, no el archivo de vídeo.
          </p>
        </section>
      )}

      <section className="preview-panel">
        <div className="preview-heading">
          <div>
            <p className="eyebrow">BIBLIOTECA LOCAL</p>
            <h2>Mis proyectos ({projects.length})</h2>
          </div>
        </div>
        {projects.length === 0 ? (
          <p className="privacy-note">Todavía no hay proyectos guardados en este navegador.</p>
        ) : projects.map((project) => (
          <article className="step" key={project.id}>
            <h2>{project.name}</h2>
            <p>
              {project.width && project.height ? `${project.width} × ${project.height} · ` : ""}
              {project.duration ? `${Math.floor(project.duration / 60)} min ${Math.floor(project.duration % 60)} s · ` : ""}
              {(project.size / (1024 * 1024)).toFixed(1)} MB
            </p>
            <button className="clear-button" type="button" onClick={() => removeProject(project.id)}>Eliminar registro</button>
          </article>
        ))}
      </section>

      <section className="steps" aria-label="Flujo de trabajo">
        {steps.map(([number, title, description]) => (
          <article className="step" key={number}>
            <span>{number}</span>
            <h2>{title}</h2>
            <p>{description}</p>
          </article>
        ))}
      </section>
      <footer>Solrac Doblaje AI · Fase 1 · Proyecto de código abierto</footer>
    </main>
  );
}
