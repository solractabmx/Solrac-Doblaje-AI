"use client";

import { useEffect, useRef, useState } from "react";

type SavedProject = {
  id: string;
  name: string;
  size: number;
  type: string;
  duration: number;
  width: number;
  height: number;
  savedAt: number;
};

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
            onTimeUpdate={(event) => setPlayhead(event.currentTarget.currentTime)}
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
              <TimelineTrack title="Voces dobladas" tone="voice" blocks={[{ start: 12, width: 22 }, { start: 40, width: 24 }, { start: 70, width: 20 }]} />
              <TimelineTrack title="Subtítulos" tone="subtitles" blocks={[{ start: 8, width: 18 }, { start: 31, width: 20 }, { start: 58, width: 25 }]} />
            </div>
            <p className="privacy-note">
              Los bloques de doblaje y subtítulos son marcadores de muestra. El control de posición ya mueve el vídeo; la edición de segmentos llegará en la siguiente fase.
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
