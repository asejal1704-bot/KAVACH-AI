
import os
import requests
from pathlib import Path
from dotenv import load_dotenv

ENV_FILE = Path(__file__).resolve().parent / ".env"
load_dotenv(ENV_FILE)

API_KEY = os.getenv("TAVILY_API_KEY")
SEARCH_URL = "https://api.tavily.com/search"


def _search_tavily(
    query,
    result_type,
    max_results=5,
    include_domains=None
):
    headers = {
        "Authorization": f"Bearer {API_KEY}",
        "Content-Type": "application/json"
    }

    payload = {
        "query": query,
        "search_depth": "basic",
        "topic": "general",
        "max_results": max_results,
        "include_answer": False,
        "include_raw_content": False
    }

    if include_domains:
        payload["include_domains"] = include_domains

    response = requests.post(
        SEARCH_URL,
        headers=headers,
        json=payload,
        timeout=30
    )
    response.raise_for_status()

    data = response.json()
    results = []

    for item in data.get("results", []):
        results.append({
            "title": item.get("title", ""),
            "url": item.get("url", ""),
            "description": item.get("content", ""),
            "score": item.get("score"),
            "result_type": result_type,
            "query": query
        })

    return results


def search_public_information(company_name, recruiter_name=""):
    company_name = (company_name or "").strip()
    recruiter_name = (recruiter_name or "").strip()

    if not API_KEY:
        return {
            "search_status": "NOT_CONFIGURED",
            "queries": [],
            "total_results": 0,
            "results": [],
            "message": "Tavily API key was not found in backend/.env."
        }

    if not company_name:
        return {
            "search_status": "NEEDS_REVIEW",
            "queries": [],
            "total_results": 0,
            "results": [],
            "message": "Company name is required."
        }

    tasks = [
        {
            "query": (
                f'"{company_name}" official website official careers '
                f'internship company India'
            ),
            "type": "COMPANY",
            "domains": None
        },
        {
            "query": (
                f'"{company_name}" company registration CIN '
                f'India Ministry of Corporate Affairs'
            ),
            "type": "COMPANY",
            "domains": ["mca.gov.in"]
        }
    ]

    if recruiter_name:
        tasks.append({
            "query": (
                f'"{recruiter_name}" "{company_name}" recruiter '
                f'employee professional profile'
            ),
            "type": "RECRUITER",
            "domains": None
        })

    all_results = []
    queries = []
    errors = []

    for task in tasks:
        queries.append(task["query"])

        try:
            results = _search_tavily(
                query=task["query"],
                result_type=task["type"],
                max_results=5,
                include_domains=task["domains"]
            )
            all_results.extend(results)

        except requests.exceptions.Timeout:
            errors.append(f"Search timed out: {task['type']}")

        except requests.exceptions.HTTPError as error:
            status = (
                error.response.status_code
                if error.response is not None else "Unknown"
            )
            errors.append(f"Tavily HTTP error {status}")

        except requests.exceptions.RequestException:
            errors.append("Could not connect to Tavily.")

        except ValueError:
            errors.append("Tavily returned an invalid response.")

    if all_results and not errors:
        status = "SUCCESS"
        message = "Public information searches completed."
    elif all_results:
        status = "PARTIAL_SUCCESS"
        message = "Some searches completed; others failed."
    else:
        status = "FAILED"
        message = "; ".join(errors) or "No search results returned."

    return {
        "search_status": status,
        "queries": queries,
        "total_results": len(all_results),
        "results": all_results,
        "errors": errors,
        "message": (
            message
            + " Search results are leads, not proof of authenticity."
        )
    }
