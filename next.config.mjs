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
    // Next.js hydration uses inline scripts and styles.
    const scriptSrc = `'self' 'unsafe-inline'${process.env.NODE_ENV === 'development' ? " 'unsafe-eval'" : ''}`;

    // Default policy. No browser-side third-party integration runs anywhere
    // except /login, so connect-src and frame-src stay closed here.
    const defaultCsp = [
      "default-src 'self'",
      `script-src ${scriptSrc}`,
      "style-src 'self' 'unsafe-inline'",
      // Firebase Storage hosts uploaded images; data:/blob: cover local previews.
      "img-src 'self' data: blob: https://storage.googleapis.com",
      // All Firestore calls are server-side only, so connect-src is 'self'.
      "connect-src 'self'",
      "font-src 'self'",
      "media-src 'self'",
      "object-src 'none'",
      "frame-src 'none'",
      "frame-ancestors 'none'",
      "base-uri 'self'",
      "form-action 'self'",
    ].join('; ');

    // /login renders app/components/FirebaseSignIn.tsx, the only browser-side
    // third-party integration: the Firebase Web SDK signs in with email and
    // password, a Google popup, or a phone number (which loads the reCAPTCHA
    // script and widget). These are the endpoints that code contacts:
    //   connect-src — Auth REST (identitytoolkit), token refresh (securetoken),
    //     Installations, the project's authDomain, and reCAPTCHA.
    //   script-src  — reCAPTCHA's api.js and the script it loads.
    //   frame-src   — the authDomain iframe/popup handler and the reCAPTCHA widget.
    //   img-src     — the reCAPTCHA widget image.
    // The authDomain must stay identical to the one in lib/firebase.ts.
    const firebaseAuthDomain = 'https://we-can-chat-13c4u.firebaseapp.com';
    const recaptcha = 'https://www.google.com/recaptcha/';

    const loginCsp = [
      "default-src 'self'",
      `script-src ${scriptSrc} ${recaptcha} https://www.gstatic.com/recaptcha/`,
      "style-src 'self' 'unsafe-inline'",
      `img-src 'self' data: blob: https://storage.googleapis.com https://www.gstatic.com/recaptcha/`,
      `connect-src 'self' https://identitytoolkit.googleapis.com https://securetoken.googleapis.com https://firebaseinstallations.googleapis.com ${firebaseAuthDomain} ${recaptcha}`,
      "font-src 'self'",
      "media-src 'self'",
      "object-src 'none'",
      `frame-src ${firebaseAuthDomain} ${recaptcha} https://recaptcha.google.com/recaptcha/`,
      "frame-ancestors 'none'",
      "base-uri 'self'",
      "form-action 'self'",
    ].join('; ');

    const securityHeaders = [
      { key: 'X-Frame-Options', value: 'DENY' },
      { key: 'X-Content-Type-Options', value: 'nosniff' },
      { key: 'Referrer-Policy', value: 'no-referrer' },
      { key: 'Permissions-Policy', value: 'camera=(), microphone=(), geolocation=()' },
    ];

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
        // Every route except /login. A browser enforces every CSP header on a
        // response, so /login cannot add a second, wider policy on top of this
        // one — it is excluded here and served its own policy below.
        source: '/((?!login).*)',
        headers: [{ key: 'Content-Security-Policy', value: defaultCsp }, ...securityHeaders],
      },
      {
        source: '/login',
        headers: [{ key: 'Content-Security-Policy', value: loginCsp }, ...securityHeaders],
      },
      ...memberPaths.map((source) => ({
        source,
        headers: [{ key: 'X-Robots-Tag', value: 'noindex, nofollow' }],
      })),
    ];
  },
};

export default nextConfig;
