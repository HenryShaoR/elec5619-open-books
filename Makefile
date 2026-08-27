.PHONY: all backend frontend test clean

all: backend frontend

backend:
	cd backend && ./gradlew bootRun

frontend: .npm-installed
	npm --prefix ./frontend run dev

.npm-installed: frontend/package.json
	npm --prefix ./frontend install
	touch $@

test:
	cd backend && ./gradlew test

clean:
	rm -f .npm-installed
	cd backend && ./gradlew --stop
