import argparse
import json
from http import HTTPStatus
from urllib.error import HTTPError
from urllib.parse import urlencode
from urllib.request import Request, urlopen


DEFAULT_API_URL = "http://localhost:8080/api"
TIMEOUT_SECONDS = 10
DEMO_PLAYERS = (
    {"username": "real_thor", "name": "Тор", "surname": "Одинсон"},
    {"username": "normalconf", "name": "Аркадий", "surname": "Глазов"},
    {"username": "thor1705", "name": "Кирилл", "surname": "Вихренко"},
    {"username": "test_player", "name": " Игрок", "surname": "Тестовый"}
)


def player_exists(users_url: str, username: str) -> bool:
    query = urlencode({"username": username})
    with urlopen(f"{users_url}/by-username?{query}", timeout=TIMEOUT_SECONDS) as response:
        players = json.load(response)
    if not isinstance(players, list):
        raise ValueError("Поиск игрока вернул ответ в неожиданном формате")
    return bool(players)


def seed_player(users_url: str, player: dict[str, str]) -> None:
    username = player["username"]
    if player_exists(users_url, username):
        print(f"Игрок {username} уже есть")
        return

    request = Request(
        users_url,
        data=json.dumps(player, ensure_ascii=False).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    try:
        with urlopen(request, timeout=TIMEOUT_SECONDS) as response:
            if response.status != HTTPStatus.CREATED:
                raise ValueError(f"Ожидался HTTP 201, получен HTTP {response.status}")
            player_id = json.load(response)
    except HTTPError:
        # Another run may have created the same username after the lookup.
        if not player_exists(users_url, username):
            raise
        print(f"Игрок {username} уже есть")
        return

    print(f"Создан игрок {player['name']} {player['surname']} ({username}, {player_id})")


def main() -> None:
    parser = argparse.ArgumentParser(description="Создать двух игроков для демонстрации")
    parser.add_argument("api_url", nargs="?", default=DEFAULT_API_URL, help="Базовый адрес REST API с /api")
    args = parser.parse_args()
    users_url = f"{args.api_url.rstrip('/')}/users"

    for player in DEMO_PLAYERS:
        try:
            seed_player(users_url, player)
        except (OSError, ValueError) as error:
            parser.exit(1, f"Не удалось подготовить игрока {player['username']} через {users_url}. {error}\n")


if __name__ == "__main__":
    main()
