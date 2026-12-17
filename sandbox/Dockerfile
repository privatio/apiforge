FROM node:20-alpine
WORKDIR /app
COPY package.json server.js ./
ENV PORT=8084
USER node
EXPOSE 8084
CMD ["node", "server.js"]
