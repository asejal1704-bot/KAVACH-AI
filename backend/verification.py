
import re
from datetime import datetime, timezone
from urllib.parse import urlparse

from search_service import search_public_information


FREE_EMAIL_PROVIDERS = {
    "gmail.com",
    "yahoo.com",
    "outlook.com",
    "hotmail.com",
    "icloud.com",
    "rediffmail.com",
    "proton.me",
    "protonmail.com"
}

GOVERNMENT_DOMAINS = {
    "mca.gov.in",
    "www.mca.gov.in",
    "gov.in",
    "nic.in"
}


def checked_at():
    return datetime.now(timezone.utc).isoformat()


def normalize_domain(url):
    if not url:
        return ""

    try:
        parsed = urlparse(
            url if "://" in url else "https://" + url
        )
        host = (parsed.hostname or "").lower()

        if host.startswith("www."):
            host = host[4:]

        return host
    except Exception:
        return ""


def get_email_domain(email):
    if not email or "@" not in email:
        return None

    return email.strip().lower().rsplit("@", 1)[-1]


def classify_source(url):
    domain = normalize_domain(url)

    if not domain:
        return "UNKNOWN"

    if (
        domain in GOVERNMENT_DOMAINS
        or domain.endswith(".gov.in")
        or domain.endswith(".nic.in")
    ):
        return "GOVERNMENT"

    return "THIRD_PARTY"


def check_email_domain(company_name, recruiter_email):
    domain = get_email_domain(recruiter_email)

    if not domain:
        return {
            "status": "NOT_PROVIDED",
            "email_domain": None,
            "message": "Recruiter email was not provided."
        }

    if not re.fullmatch(
        r"[a-z0-9.-]+\.[a-z]{2,}",
        domain
    ):
        return {
            "status": "INVALID_EMAIL_DOMAIN",
            "email_domain": domain,
            "message": "The email domain format is invalid."
        }

    if domain in FREE_EMAIL_PROVIDERS:
        return {
            "status": "PERSONAL_EMAIL",
            "email_domain": domain,
            "message": (
                "Personal email provider detected. "
                "This is a warning, not proof of fraud."
            )
        }

    company_words = re.findall(
        r"[a-z0-9]+",
        (company_name or "").lower()
    )

    domain_name = domain.split(".")[0]

    matching_words = [
        word for word in company_words
        if len(word) >= 4 and word in domain_name
    ]

    if matching_words:
        return {
            "status": "POSSIBLE_DOMAIN_MATCH",
            "email_domain": domain,
            "message": (
                "The email domain contains a company-name match. "
                "Domain ownership is not independently confirmed."
            )
        }

    return {
        "status": "DOMAIN_REVIEW_REQUIRED",
        "email_domain": domain,
        "message": (
            "The email domain does not obviously match the company name."
        )
    }


def extract_cin(text):
    if not text:
        return None

    match = re.search(
        r"\b[LUF][0-9]{5}[A-Z]{2}[0-9]{4}[A-Z]{6}\b",
        text.upper()
    )

    return match.group(0) if match else None


def separate_search_results(search_results):
    company_results = []
    recruiter_results = []

    for item in search_results:
        result_type = (
            item.get("result_type", "").upper()
        )

        if result_type == "COMPANY":
            company_results.append(item)

        elif result_type == "RECRUITER":
            recruiter_results.append(item)

    return company_results, recruiter_results


def match_company_result(company_name, item):
    words = [
        word for word in re.findall(
            r"[a-z0-9]+",
            (company_name or "").lower()
        )
        if len(word) >= 3
    ]

    if not words:
        return False

    title = (item.get("title") or "").lower()
    description = (item.get("description") or "").lower()
    domain = normalize_domain(item.get("url", ""))

    text = f"{title} {description} {domain}"

    return any(word in text for word in words)


def check_company_search_results(
    company_name,
    company_results
):
    matching_results = []
    government_results = []
    third_party_results = []
    cin_candidates = []
    website_candidates = []

    for item in company_results:
        if not match_company_result(company_name, item):
            continue

        url = item.get("url", "")
        source_type = classify_source(url)

        result = {
            "title": item.get("title", ""),
            "url": url,
            "description": item.get("description", ""),
            "source_type": source_type,
            "search_score": item.get("score"),
            "checked_at": checked_at()
        }

        matching_results.append(result)

        text = (
            (item.get("title") or "")
            + " "
            + (item.get("description") or "")
        )

        cin = extract_cin(text)

        if cin:
            cin_candidates.append({
                "cin": cin,
                "source_url": url,
                "source_type": source_type,
                "status": "UNCONFIRMED_CANDIDATE"
            })

        domain = normalize_domain(url)

        if domain:
            website_candidates.append({
                "domain": domain,
                "source_url": url,
                "source_type": source_type,
                "status": "CANDIDATE_NOT_CONFIRMED"
            })

        if source_type == "GOVERNMENT":
            government_results.append(result)
        else:
            third_party_results.append(result)

    if government_results:
        status = "GOVERNMENT_SOURCE_FOUND"
    elif matching_results:
        status = "PUBLIC_PRESENCE_FOUND"
    else:
        status = "NO_MATCHING_RESULTS"

    return {
        "status": status,
        "matching_results": matching_results,
        "government_results": government_results,
        "third_party_results": third_party_results,
        "cin_candidates": list({
            item["cin"]: item
            for item in cin_candidates
        }.values()),
        "website_candidates": list({
            item["domain"]: item
            for item in website_candidates
        }.values()),
        "official_website_confirmed": False,
        "mca_registration_confirmed": False,
        "message": (
            "Search results are leads only. "
            "They do not independently confirm company registration "
            "or official website ownership."
        )
    }


def check_recruiter_search_results(
    recruiter_name,
    company_name,
    recruiter_results
):
    matching_results = []

    recruiter_name = (
        recruiter_name or ""
    ).strip().lower()

    company_name = (
        company_name or ""
    ).strip().lower()

    for item in recruiter_results:
        title = (item.get("title") or "").lower()
        description = (
            item.get("description") or ""
        ).lower()

        text = f"{title} {description}"

        name_match = (
            bool(recruiter_name)
            and recruiter_name in text
        )

        company_match = (
            bool(company_name)
            and company_name in text
        )

        if name_match and company_match:
            matching_results.append({
                "title": item.get("title", ""),
                "url": item.get("url", ""),
                "description": item.get("description", ""),
                "source_type": classify_source(
                    item.get("url", "")
                ),
                "checked_at": checked_at()
            })

    if matching_results:
        status = "PUBLIC_REFERENCES_FOUND"
        message = (
            "Recruiter and company references were found. "
            "Identity and employment are not confirmed."
        )
    elif not recruiter_name:
        status = "NOT_PROVIDED"
        message = "Recruiter name was not provided."
    else:
        status = "NO_MATCHING_RESULTS"
        message = "No matching recruiter references were found."

    return {
        "status": status,
        "matching_results": matching_results,
        "identity_confirmed": False,
        "employment_confirmed": False,
        "message": message
    }


def build_evidence(
    company_check,
    recruiter_check,
    email_check
):
    evidence = []

    for item in company_check["matching_results"]:
        evidence.append({
            "claim": "Public company information",
            "source_url": item["url"],
            "source_type": item["source_type"],
            "source_title": item["title"],
            "verification": "SEARCH_LEAD_NOT_CONFIRMED",
            "checked_at": item["checked_at"]
        })

    for item in recruiter_check["matching_results"]:
        evidence.append({
            "claim": "Public recruiter reference",
            "source_url": item["url"],
            "source_type": item["source_type"],
            "source_title": item["title"],
            "verification": "IDENTITY_NOT_CONFIRMED",
            "checked_at": item["checked_at"]
        })

    evidence.append({
        "claim": "Recruiter email domain",
        "source_url": None,
        "source_type": "USER_PROVIDED",
        "source_title": email_check.get("email_domain"),
        "verification": email_check["status"],
        "checked_at": checked_at()
    })

    return evidence


def create_verification_summary(
    company_check,
    recruiter_check,
    email_check,
    missing_information,
    search_status
):
    issues = []

    for field in missing_information:
        issues.append(f"{field} was not provided.")

    if company_check["status"] == "NO_MATCHING_RESULTS":
        issues.append("No matching company information was found.")

    if recruiter_check["status"] == "NO_MATCHING_RESULTS":
        issues.append("No matching recruiter references were found.")

    if recruiter_check["status"] == "PUBLIC_REFERENCES_FOUND":
        issues.append(
            "Recruiter identity and company employment are not confirmed."
        )

    if email_check["status"] == "PERSONAL_EMAIL":
        issues.append("Recruiter is using a personal email provider.")

    if email_check["status"] == "DOMAIN_REVIEW_REQUIRED":
        issues.append("Recruiter email domain requires review.")

    if search_status != "SUCCESS":
        issues.append("Public information search was incomplete.")

    company_government_evidence = bool(
        company_check["government_results"]
    )

    if company_government_evidence:
        company_status = "PARTIALLY_VERIFIED"
    else:
        company_status = "UNVERIFIED"

    if (
        recruiter_check["status"] == "PUBLIC_REFERENCES_FOUND"
        and email_check["status"] == "POSSIBLE_DOMAIN_MATCH"
    ):
        recruiter_status = "PARTIALLY_VERIFIED"
    else:
        recruiter_status = "UNVERIFIED"

    # Search references alone never establish full verification.
    overall_status = "UNVERIFIED"

    if (
        company_status == "PARTIALLY_VERIFIED"
        or recruiter_status == "PARTIALLY_VERIFIED"
    ):
        overall_status = "PARTIALLY_VERIFIED"

    return {
        "overall_status": overall_status,
        "company_status": company_status,
        "recruiter_status": recruiter_status,
        "email_status": email_check["status"],
        "company_search_status": company_check["status"],
        "recruiter_search_status": recruiter_check["status"],
        "matching_public_profiles": len(
            recruiter_check["matching_results"]
        ),
        "issues_found": issues,
        "final_message": (
            "Verification is evidence-based. Search references and "
            "email-domain matches do not prove company or recruiter identity."
        )
    }


def verify_company(
    company_name="",
    recruiter_name="",
    recruiter_email="",
    contact_info=""
):
    company_name = (company_name or "").strip()
    recruiter_name = (recruiter_name or "").strip()
    recruiter_email = (recruiter_email or "").strip()
    contact_info = (contact_info or "").strip()

    missing_information = []

    if not company_name:
        missing_information.append("Company name")

    if not recruiter_name:
        missing_information.append("Recruiter name")

    if not recruiter_email:
        missing_information.append("Recruiter email")

    if not contact_info:
        missing_information.append("Recruiter contact information")

    email_check = check_email_domain(
        company_name,
        recruiter_email
    )

    try:
        public_search = search_public_information(
            company_name=company_name,
            recruiter_name=recruiter_name
        )
    except Exception:
        public_search = {
            "search_status": "FAILED",
            "results": [],
            "message": "Public information search failed."
        }

    search_results = public_search.get("results", [])

    company_results, recruiter_results = (
        separate_search_results(search_results)
    )

    company_check = check_company_search_results(
        company_name,
        company_results
    )

    recruiter_check = check_recruiter_search_results(
        recruiter_name,
        company_name,
        recruiter_results
    )

    evidence = build_evidence(
        company_check,
        recruiter_check,
        email_check
    )

    summary = create_verification_summary(
        company_check,
        recruiter_check,
        email_check,
        missing_information,
        public_search.get("search_status", "FAILED")
    )

    return {
        # Existing response fields preserved
        "verification_status": summary["overall_status"],
        "verification_summary": summary,
        "company_name": company_name or None,
        "recruiter_verification": (
            "INFORMATION_PROVIDED"
            if recruiter_name or recruiter_email or contact_info
            else "NOT_PROVIDED"
        ),
        "email_domain_check": email_check,
        "company_search_check": company_check,
        "recruiter_identity_check": recruiter_check,
        "evidence": evidence,
        "missing_information": missing_information,
        "public_search": public_search,

        # Additional company verification details
        "official_company_details": {
            "official_website": None,
            "website_candidates": company_check["website_candidates"],
            "cin": None,
            "cin_candidates": company_check["cin_candidates"],
            "registration_status": "NOT_CONFIRMED",
            "registered_address": None,
            "mca_registration_confirmed": False
        },

        # Additional recruiter verification details
        "recruiter_details": {
            "name": recruiter_name or None,
            "email": recruiter_email or None,
            "contact_info": contact_info or None,
            "identity_confirmed": False,
            "employment_confirmed": False
        },

        "note": (
            "A company or recruiter is not marked VERIFIED merely because "
            "public search results or a matching email domain were found. "
            "Official registry and identity checks are still required."
        )
    }
