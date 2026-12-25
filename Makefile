# Переменные
GRADLE := ./gradlew

# Цель по умолчанию
.DEFAULT_GOAL := help

# Все цели — не файлы, а команды
.PHONY: help build run test check clean verify sonar checkstyle

## help: Показать список доступных команд
help:
	@echo "Доступные команды:"
	@grep -E '^## ' Makefile | sed 's/## /  /'

## build: Собрать проект (без тестов)
build:
	$(GRADLE) clean build -x test

## run: Запустить приложение
run:
	$(GRADLE) run

## test: Запустить тесты
test:
	$(GRADLE) test jacocoTestReport

## check: Полная проверка (тесты + покрытие JaCoCo)
check:
	$(GRADLE) check

## verify: Альтернатива check — только проверка покрытия
verify:
	$(GRADLE) jacocoTestCoverageVerification

## clean: Очистить артефакты сборки
clean:
	$(GRADLE) clean

## sonar: Отправить отчёт в SonarQube (требует настройки плагина в build.gradle.kts)
sonar:
	$(GRADLE) sonarqube

## checkstyle: Проверка стиля кода (требует настройки плагина в build.gradle.kts)
checkstyle:
	$(GRADLE) checkstyleMain checkstyleTest
