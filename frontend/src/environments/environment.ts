// Development (ng serve): proxy.conf.json forwards /api/ to the backend on port 8080, so the app and
// the API share one origin as in production. The session cookie and the CSRF token need that.
export const environment = {
  apiUrl: '/api',
};
