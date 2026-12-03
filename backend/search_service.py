
import os
import requests

from pathlib import Path
from dotenv import load_dotenv


# Load API key from backend/.env
ENV_FILE = Path(__file__).resolve().parent / ".env"
load_dotenv(ENV_FILE)

API_KEY = os.getenv("YDC_API_KEY")

SEARCH_URL = "https://ydc-index.io/v1/search"


def search_public_information(company_name, recruiter_name=""):

    if not API_KEY:
        return {
            "search_status": "NOT_CONFIGURED",
            "results": [],
            "message": "You.com API key was not found."
        }

    if not company_name.strip():
        return {
            "search_status": "NEEDS_REVIEW",
            "results": [],
            "message": "Company name is required for public information search."
        }

    # Prepare search query
    query = (
        f'"{company_name}" company official website '
        f'company registration India'
    )

    if recruiter_name.strip():
        query += f' "{recruiter_name}" recruiter'

    headers = {
        "X-API-Key": API_KEY,
        "Content-Type": "application/json"
    }

    payload = {
        "query": query,
        "count": 5,
        "country": "IN",
        "language": "EN"
    }

    try:
        response = requests.post(
            SEARCH_URL,
            headers=headers,
            json=payload,
            timeout=30
        )

        response.raise_for_status()

        data = response.json()

        web_results = (
            data.get("results", {}).get("web", [])
        )

        results = []

        for item in web_results:

            results.append({
                "title": item.get("title", ""),
                "url": item.get("url", ""),
                "description": item.get("description", "")
            })

        return {
            "search_status": "SUCCESS",
            "query": query,
            "total_results": len(results),
            "results": results,
            "message": (
                "Public web search completed. "
                "Search results are leads for review, "
                "not proof of company authenticity."
            )
        }

    except requests.exceptions.Timeout:
        return {
            "search_status": "FAILED",
            "results": [],
            "message": "Public web search timed out."
        }

    except requests.exceptions.HTTPError as error:
        status_code = (
            error.response.status_code
            if error.response is not None else None
        )

        return {
            "search_status": "FAILED",
            "results": [],
            "message": f"You.com API returned HTTP {status_code}."
        }

    except requests.exceptions.RequestException:
        return {
            "search_status": "FAILED",
            "results": [],
            "message": "Could not connect to the public search service."
        }

    except ValueError:
        return {
            "search_status": "FAILED",
            "results": [],
            "message": "The search service returned an invalid response."
        }
