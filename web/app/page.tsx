export default function HomePage() {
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
          Tus archivos permanecen en tu dispositivo.
        </p>
        <button className="primary" type="button" disabled>
          Importación de vídeo · Próximamente
        </button>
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
