/** @type {import('next').NextConfig} */
const previewOrigins = process.env.BASE44_PREVIEW_MODE === '1' && process.env.BASE44_PUBLIC_HOST_SUFFIX
  ? [`3000-${process.env.BASE44_PUBLIC_HOST_SUFFIX}`]
  : [];

const nextConfig = {
  reactStrictMode: true,

  // Only set in the Base44 sandbox preview, where the dev server is reached
  // through a proxied host. Empty everywhere else.
  allowedDevOrigins: previewOrigins,

  images: {
    remotePatterns: [
      {
        protocol: 'https',
        hostname: 'storage.googleapis.com',
        port: '',
        pathname: '/**',
      },
    ],
    formats: ['image/avif', 'image/webp'],
  },
  outputFileTracingIncludes: {
    '/api/archive-media/[filename]': ['./assets/community-media/archive/**/*'],
  },

  async redirects() {
    return [
      // Legacy static-host URLs
      { source: '/index.html', destination: '/', permanent: true },
      { source: '/login.html', destination: '/login', permanent: true },
      { source: '/about.html', destination: '/about', permanent: true },
      { source: '/bulletin.html', destination: '/bulletin', permanent: true },
      { source: '/calendar.html', destination: '/calendar', permanent: true },
      { source: '/community.html', destination: '/community', permanent: true },
      { source: '/zine.html', destination: '/shop', permanent: true },
      { source: '/admin-login.html', destination: '/admin-login', permanent: true },
      { source: '/organizing.html', destination: '/care', permanent: true },
      { source: '/education.html', destination: '/care', permanent: true },
      { source: '/care.html', destination: '/care', permanent: true },
      { source: '/privacy.html', destination: '/privacy', permanent: true },
      { source: '/terms.html', destination: '/terms', permanent: true },
      { source: '/accessibility.html', destination: '/accessibility', permanent: true },
      // Consolidated routes
      { source: '/events', destination: '/calendar', permanent: true },
      { source: '/shop/success', destination: '/donate', permanent: true },
      { source: '/chatroom-spec', destination: '/chat', permanent: true },
      { source: '/organizing', destination: '/care', permanent: true },
      { source: '/education', destination: '/care', permanent: true },
      { source: '/zines', destination: '/shop', permanent: true },
    ];
  },

  async headers() {
    const csp = [
      "default-src 'self'",
      // Next.js hydration uses inline scripts and styles. The Google/gstatic
      // origins load only Firebase Auth's reCAPTCHA script for phone sign-in.
      `script-src 'self' 'unsafe-inline' https://apis.google.com https://www.gstatic.com https://www.google.com${process.env.NODE_ENV === 'development' ? " 'unsafe-eval'" : ''}`,
      "style-src 'self' 'unsafe-inline'",
      // Firebase Storage hosts uploaded images; data:/blob: cover local previews.
      // www.google.com serves reCAPTCHA's image assets.
      "img-src 'self' data: blob: https://storage.googleapis.com https://www.google.com",
      // Client-side Firebase Auth (email/password, Google popup, phone) calls
      // identitytoolkit/securetoken/apis.google.com. Firestore and Storage stay
      // server-side only, so no firebaseio.com/firestore endpoints are allowed.
      "connect-src 'self' https://apis.google.com https://*.googleapis.com",
      "font-src 'self'",
      "media-src 'self'",
      "object-src 'none'",
      // reCAPTCHA's invisible widget (phone sign-in) renders in a Google iframe.
      "frame-src https://www.google.com",
      "frame-ancestors 'none'",
      "base-uri 'self'",
      "form-action 'self'",
    ].join('; ');

    const memberPaths = [
      '/admin/:path*',
      '/ai-chat/:path*',
      '/archive/:path*',
      '/bulletin/:path*',
      '/calendar/:path*',
      '/care/:path*',
      '/chat/:path*',
      '/community/:path*',
      '/shop/:path*',
    ];

    return [
      {
        source: '/:path*',
        headers: [
          { key: 'Content-Security-Policy', value: csp },
          { key: 'X-Frame-Options', value: 'DENY' },
          { key: 'X-Content-Type-Options', value: 'nosniff' },
          { key: 'Referrer-Policy', value: 'no-referrer' },
          { key: 'Permissions-Policy', value: 'camera=(), microphone=(), geolocation=()' },
        ],
      },
      ...memberPaths.map((source) => ({
        source,
        headers: [{ key: 'X-Robots-Tag', value: 'noindex, nofollow' }],
      })),
    ];
  },
};

export default nextConfig;
