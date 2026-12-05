FROM node:22-bookworm-slim AS build
WORKDIR /nexus
ENV NEXT_TELEMETRY_DISABLED=1
COPY package.json package-lock.json ./
COPY packages/contracts/package.json packages/contracts/
COPY apps/web/package.json apps/web/
RUN npm ci --no-audit --no-fund
COPY packages packages
COPY apps/web apps/web
RUN npm run build

FROM node:22-bookworm-slim
WORKDIR /nexus
ENV NODE_ENV=production NEXT_TELEMETRY_DISABLED=1
COPY --from=build --chown=node:node /nexus /nexus
USER node
CMD ["npm","run","start","-w","@nexus/web","--","-H","0.0.0.0","-p","3000"]
