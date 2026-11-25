## Multi-stage Dockerfile for TaskFlow frontend
# ---------- Build stage ----------
FROM node:20-alpine AS builder
WORKDIR /app

# Install dependencies (including only production dependencies)
COPY package.json package-lock.json* .
RUN npm ci --omit=dev && npm cache clean --force

# Copy source files
COPY . .

# Set environment variable for Vite build (fallback to /api/v1 when building for Docker)
ARG VITE_API_BASE_URL=/api/v1
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL

# Build the app
RUN npm run build

# ---------- Production stage (nginx) ----------
FROM nginx:stable-alpine AS production
# Copy custom nginx configuration
COPY nginx.conf /etc/nginx/conf.d/default.conf
# Copy built files from builder
COPY --from=builder /app/dist /usr/share/nginx/html

EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]