"use client";

import { useEffect, useState } from "react";

export default function HomePage() {
  const [video, setVideo] = useState<File | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);

  useEffect(() => {
    if (!video) {
      setPreviewUrl(null);
      return;
    }
    const url = URL.createObjectURL(video);
    setPreviewUrl(url);
    return () => URL.revokeObjectURL(url);
  }, [video]);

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
            onChange={(event) => setVideo(event.target.files?.[0] ?? null)}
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
          <video className="video-preview" src={previewUrl} controls playsInline />
          <p className="privacy-note">
            El archivo se mantiene en esta sesión del navegador. Todavía no se ha enviado ni procesado.
          </p>
        </section>
      )}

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
