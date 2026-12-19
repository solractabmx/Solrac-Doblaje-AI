"use client";

import { useEffect, useState } from "react";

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

export default function HomePage() {
  const [video, setVideo] = useState<File | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [duration, setDuration] = useState(0);
  const [dimensions, setDimensions] = useState({ width: 0, height: 0 });
  const [projects, setProjects] = useState<SavedProject[]>([]);
  const [notice, setNotice] = useState("");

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
            className="video-preview"
            src={previewUrl}
            controls
            playsInline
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
