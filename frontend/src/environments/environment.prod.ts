// Production build target — swapped in via angular.json fileReplacements.
// On Render this file is regenerated at build time from the API_BASE_URL
// environment variable (see scripts/set-api-url.js and render.yaml); the build
// fails if API_BASE_URL is missing or malformed there.
// For a manual build, replace the placeholder below with your backend's URL + "/api".
export const environment = {
  production: true,
  apiBaseUrl: 'https://REPLACE-WITH-YOUR-BACKEND.onrender.com/api',
};
