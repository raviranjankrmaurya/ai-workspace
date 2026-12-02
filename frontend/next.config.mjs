/** @type {import('next').NextConfig} */
const nextConfig = {
  reactStrictMode: true,
  // Standalone output is for self-hosting (Docker). Vercel builds its own server bundle, and asking
  // for standalone there only wastes build time.
  output: process.env.VERCEL ? undefined : "standalone",
  poweredByHeader: false,
  eslint: { ignoreDuringBuilds: true },
};

export default nextConfig;
