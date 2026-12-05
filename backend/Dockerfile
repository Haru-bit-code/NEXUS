FROM python:3.12-slim
WORKDIR /nexus
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
COPY backend/requirements*.txt backend/
RUN pip install --no-cache-dir -r backend/requirements-postgres.txt
COPY backend/nexus backend/nexus
COPY packages/contracts packages/contracts
RUN useradd -m nexus && mkdir -p .local/nexus && chown -R nexus:nexus .local
USER nexus
CMD ["python","-m","uvicorn","backend.nexus.main:app","--host","0.0.0.0","--port","4101"]
