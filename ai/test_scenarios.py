import httpx

BASE_URL = "http://127.0.0.1:8000"

CRITERIA = [
    {"id": 1, "text": "Коммерческая разработка на Java от двух лет"},
    {"id": 2, "text": "Практический опыт со Spring Boot"},
    {"id": 3, "text": "Опыт работы с PostgreSQL"},
]

CANDIDATES = [
    (
        "Анна Соколова",
        "Анна Соколова. Три года коммерческой разработки на Java. Писала сервисы на Spring Boot. Настраивала индексы в PostgreSQL.",
        ["MATCHED", "MATCHED", "MATCHED"],
    ),
    (
        "Данияр Юсупов",
        "Данияр Юсупов. Один год коммерческой разработки на Java. Поддерживал сервис на Spring Boot. PostgreSQL не использовал.",
        ["NOT_MATCHED", "MATCHED", "NOT_MATCHED"],
    ),
    (
        "Мария Волкова",
        "Мария Волкова. Работала на Java, коммерческий стаж не указан. Писала SQL-запросы для отчётности.",
        ["INSUFFICIENT_DATA", "INSUFFICIENT_DATA", "INSUFFICIENT_DATA"],
    ),
    (
        "Артём Ли",
        "Артём Ли. Два года коммерческой разработки на Java. Со Spring Boot пока не работал. Поддерживал PostgreSQL.",
        ["MATCHED", "NOT_MATCHED", "MATCHED"],
    ),
    (
        "Ким Алина",
        "Ким Алина. Четыре года коммерческой разработки на Java. Использовала Spring Boot. Работала с базами данных.",
        ["MATCHED", "MATCHED", "INSUFFICIENT_DATA"],
    ),
]


def test_metadata(client: httpx.Client):
    print("\n=== 1. ПРОВЕРКА ИЗВЛЕЧЕНИЯ ИМЕНИ ===")
    r1 = client.post(
        "/internal/resume-metadata",
        json={"resumeText": CANDIDATES[0][1]},
    )
    print("Анна Соколова ->", r1.status_code, r1.json())

    r2 = client.post(
        "/internal/resume-metadata",
        json={"resumeText": "Опыт работы backend-разработчиком 3 года. Docker, Git, Linux."},
    )
    print("Без имени ->", r2.status_code, r2.json())


def test_five_candidates(client: httpx.Client):
    print("\n=== 2. ПРОВЕРКА 5 РЕЗЮМЕ ПО КРИТЕРИЯМ ===")
    for label, resume_text, expected_statuses in CANDIDATES:
        resp = client.post(
            "/internal/evaluations",
            json={"resumeText": resume_text, "criteria": CRITERIA},
        )
        print(f"\nКандидат: {label} | HTTP {resp.status_code}")
        if resp.status_code != 200:
            print("Ответ:", resp.json())
            continue

        results = resp.json()["results"]
        actual_statuses = [item["status"] for item in results]
        print("Ожидалось:", expected_statuses)
        print("Факт:     ", actual_statuses)
        for item in results:
            print(
                f"  - id={item['criterionId']}: {item['status']} | "
                f"quote={item['quote']!r} | explanation={item['explanation']}"
            )


def test_compound_criterion(client: httpx.Client):
    print("\n=== 3. ПРОВЕРКА СОСТАВНОГО УСЛОВИЯ (ЧЕРЕЗ 'И') ===")
    resp = client.post(
        "/internal/evaluations",
        json={
            "resumeText": "Ким Алина. Четыре года коммерческой разработки на Java. Использовала Spring Boot. Работала с базами данных.",
            "criteria": [
                {"id": 10, "text": "Опыт со Spring Boot и знание Docker"}
            ],
        },
    )
    print("HTTP:", resp.status_code)
    print(resp.json())


def test_bad_request(client: httpx.Client):
    print("\n=== 4. ПРОВЕРКА НЕКОРРЕКТНОГО ВХОДА (ОЖИДАЕМ 400) ===")
    resp = client.post(
        "/internal/evaluations",
        json={"resumeText": "   ", "criteria": []},
    )
    print("HTTP:", resp.status_code, "| JSON:", resp.json())


def test_ollama_down(client: httpx.Client):
    print("\n=== 5. ПРОВЕРКА ПРИ ВЫКЛЮЧЕННОЙ OLLAMA (ОЖИДАЕМ 502/503) ===")
    resp = client.post(
        "/internal/evaluations",
        json={
            "resumeText": CANDIDATES[0][1],
            "criteria": [CRITERIA[0]],
        },
    )
    print("HTTP:", resp.status_code, "| JSON:", resp.json())


if __name__ == "__main__":
    with httpx.Client(base_url=BASE_URL, timeout=120.0) as client:
        # Сначала прогоняем тесты, когда Ollama включена:
        test_metadata(client)
        test_five_candidates(client)
        test_compound_criterion(client)
        test_bad_request(client)

        # Раскомментируй строку ниже, когда остановишь Ollama, чтобы проверить сценарий недоступности:
        # test_ollama_down(client)