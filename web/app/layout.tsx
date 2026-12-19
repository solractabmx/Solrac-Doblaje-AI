import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Solrac Doblaje AI",
  description: "Estudio local de traducción y doblaje audiovisual con IA."
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="es">
      <body>{children}</body>
    </html>
  );
}
