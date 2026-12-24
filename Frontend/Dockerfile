FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json local-build-ca.cr[t] ./
RUN --mount=type=cache,target=/root/.npm if [ -s local-build-ca.crt ]; then export NODE_EXTRA_CA_CERTS=/app/local-build-ca.crt; fi; npm ci --no-audit --no-fund
COPY . .
RUN NG_BUILD_MAX_WORKERS=2 npm run build
FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/aquawise-tunisia/browser /usr/share/nginx/html
