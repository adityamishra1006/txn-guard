
from fastapi import FastAPI
from prometheus_fastapi_instrumentator import Instrumentator

app = FastAPI(
    title="TxnGuard ML Scoring Service",
    description="Machine learning service for real-time transaction fraud scoring",
    version="1.0.0"
)

# Expose Prometheus metrics at /metrics
Instrumentator().instrument(app).expose(app)


@app.get("/health")
def health_check():
    return {
        "service": "ml-scoring-service",
        "status": "UP"
    }


@app.get("/")
def root():
    return {
        "message": "Welcome to TxnGuard ML Scoring Service"
    }
