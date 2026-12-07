// `||`, not `??`: production builds define VITE_APP_API_URL as an empty string
// (the web app calls its API same-origin).
export const getAbsoluteApiUrl = () =>
  import.meta.env.VITE_APP_API_URL || window.location.origin;
