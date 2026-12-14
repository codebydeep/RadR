# stage 1
FROM node:24-alpine AS builder

WORKDIR /app

COPY package*.json ./

RUN npm ci

COPY . .

RUN npm run build

# stage 2
FROM nginx:1.28-alpine

# Install security updates from this image's Alpine repositories.
RUN apk upgrade --no-cache

# Require the patched revision identified by the frontend Trivy report.
# Fail the build if the configured repositories cannot supply it.
RUN apk add --no-cache --upgrade 'nginx>=1.28.3-r8'

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=builder /app/dist /usr/share/nginx/html

# Give the unprivileged worker writable cache paths and a PID under /tmp.
RUN sed -i 's@/var/run/nginx.pid@/tmp/nginx.pid@' /etc/nginx/nginx.conf \
    && chown -R 101:101 /var/cache/nginx

USER 101:101

EXPOSE 8080
