FROM node:20-alpine AS builder

WORKDIR /app

COPY "Insight Package Store/package.json" "Insight Package Store/package-lock.json*" ./Insight Package Store/
WORKDIR /app/Insight Package Store
RUN npm ci

COPY shared /app/shared
COPY ["Insight Package Store/tsconfig.json", "./tsconfig.json"]
COPY ["Insight Package Store/src", "./src"]
COPY ["Insight Package Store/tests", "./tests"]

RUN npm run build

FROM node:20-alpine AS runtime

ENV NODE_ENV=production

WORKDIR /app/Insight Package Store

COPY "Insight Package Store/package.json" "Insight Package Store/package-lock.json*" ./
RUN npm ci --omit=dev && npm cache clean --force

COPY --from=builder --chown=node:node /app/Insight Package Store/dist ./dist

RUN mkdir -p packages && chown node:node packages

USER node

EXPOSE 8080

CMD ["node", "dist/Insight Package Store/src/index.js"]
