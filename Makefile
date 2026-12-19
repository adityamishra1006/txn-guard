.PHONY: help up down restart logs ps

help:
	@echo "TxnGuard Infrastructure Commands"
	@echo "make up      - Start infrastructure"
	@echo "make down    - Stop infrastructure"
	@echo "make restart - Restart infrastructure"
	@echo "make logs    - Follow infrastructure logs"
	@echo "make ps      - Show running containers"

up:
	docker compose up -d

down:
	docker compose down

restart:
	docker compose restart

logs:
	docker compose logs -f

ps:
	docker compose ps
