FROM node:20-alpine AS builder

WORKDIR /app

COPY backend/package.json backend/package-lock.json* ./backend/
RUN cd backend && npm ci

COPY shared/package-store ./shared/package-store
COPY backend/tsconfig.json ./backend/tsconfig.json
COPY backend/src ./backend/src
COPY backend/tests ./backend/tests

RUN cd backend && npm run build

FROM node:20-alpine AS runtime

ENV NODE_ENV=production

WORKDIR /app/backend

COPY backend/package.json backend/package-lock.json* ./
RUN npm ci --omit=dev && npm cache clean --force

COPY --from=builder --chown=node:node /app/backend/dist ./dist

RUN mkdir -p "/app/Insight Package Store/packages" && chown -R node:node "/app/Insight Package Store"

USER node

EXPOSE 8080

CMD ["node", "dist/backend/src/server.js"]
