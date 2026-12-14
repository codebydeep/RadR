# stage 1
FROM node:24-alpine AS builder

WORKDIR /app

COPY package*.json ./

RUN npm ci

COPY . .

RUN npm run build

# stage 2
FROM nginx:1.30.9-alpine

# Install security updates from this image's Alpine repositories.
RUN apk upgrade --no-cache

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=builder /app/dist /usr/share/nginx/html

# Give the unprivileged worker writable cache paths and a PID under /tmp.
RUN sed -i 's@/var/run/nginx.pid@/tmp/nginx.pid@' /etc/nginx/nginx.conf \
    && chown -R 101:101 /var/cache/nginx

USER 101:101

EXPOSE 8080
