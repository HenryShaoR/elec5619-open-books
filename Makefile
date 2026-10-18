BACKEND_FILES := $(shell find backend/src backend/gradle backend/build.gradle backend/settings.gradle backend/Dockerfile backend/gradlew -type f 2>/dev/null)

.PHONY: all backend redis frontend test clean

all: backend frontend

backend: .backend-built
	stripe listen --all-snapshot --forward-to localhost:8080/api/webhooks/stripe/platform &
	docker compose -f backend/docker-compose.yml up --no-deps backend

redis:
	docker compose -f backend/docker-compose.yml up -d --no-recreate redis > redis.log

.backend-built: $(BACKEND_FILES) backend/docker-compose.yml | redis
	docker compose -f backend/docker-compose.yml up --build --no-deps -d backend
	touch $@

frontend: .npm-installed
	npm --prefix ./frontend run dev > frontend.log

.npm-installed: frontend/package.json
	npm --prefix ./frontend install
	touch $@

test:
	cd backend && ./gradlew test

clean:
	rm -f .npm-installed .backend-built
	docker compose -f backend/docker-compose.yml down --volumes --remove-orphans
