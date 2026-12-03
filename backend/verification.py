
import re

from search_service import search_public_information


FREE_EMAIL_PROVIDERS = {
    "gmail.com",
    "yahoo.com",
    "outlook.com",
    "hotmail.com",
    "icloud.com",
    "rediffmail.com"
}


def get_email_domain(email):
    if not email or "@" not in email:
        return None

    return email.strip().lower().split("@")[-1]


def check_email_domain(company_name, recruiter_email):

    domain = get_email_domain(recruiter_email)

    if not domain:
        return {
            "status": "NOT_PROVIDED",
            "email_domain": None,
            "message": "Recruiter email was not provided."
        }

    if domain in FREE_EMAIL_PROVIDERS:
        return {
            "status": "PERSONAL_EMAIL",
            "email_domain": domain,
            "message": (
                "A personal email provider is being used. "
                "Verify the recruiter through an official company channel."
            )
        }

    company_words = re.findall(
        r"[a-z0-9]+",
        company_name.lower()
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
                "The email domain contains part of the company name. "
                "This is not proof of authenticity."
            )
        }

    return {
        "status": "DOMAIN_REVIEW_REQUIRED",
        "email_domain": domain,
        "message": (
            "The email domain does not obviously match the company name. "
            "Independent verification is recommended."
        )
    }


def check_recruiter_search_results(
    recruiter_name,
    company_name,
    search_results
):

    matching_results = []
    unrelated_results = []

    for item in search_results:

        title = item.get("title", "").lower()
        description = item.get("description", "").lower()

        combined_text = title + " " + description

        name_match = (
            recruiter_name.lower() in combined_text
            if recruiter_name else False
        )

        company_match = (
            company_name.lower() in combined_text
            if company_name else False
        )

        if name_match and company_match:
            matching_results.append(item)
        else:
            unrelated_results.append(item)

    return {
        "matching_results": matching_results,
        "unrelated_results": unrelated_results,
        "identity_confirmed": False,
        "message": (
            "Search results are possible identity leads only. "
            "They do not confirm the recruiter's identity."
        )
    }


def create_verification_summary(
    company_name,
    email_domain_check,
    recruiter_identity_check,
    public_search
):

    email_status = email_domain_check["status"]

    matching_profiles = len(
        recruiter_identity_check["matching_results"]
    )

    search_status = public_search["search_status"]

    issues = []

    if not company_name:
        issues.append("Company name is missing.")

    if email_status == "PERSONAL_EMAIL":
        issues.append(
            "Recruiter is using a personal email provider."
        )

    elif email_status == "DOMAIN_REVIEW_REQUIRED":
        issues.append(
            "Recruiter email domain needs independent verification."
        )

    elif email_status == "NOT_PROVIDED":
        issues.append("Recruiter email was not provided.")

    if matching_profiles:
        issues.append(
            "Public profiles were found, but recruiter identity "
            "has not been confirmed."
        )
    else:
        issues.append(
            "No matching recruiter profile was identified "
            "in the returned search results."
        )

    if search_status != "SUCCESS":
        issues.append(
            "Public information search was unsuccessful."
        )

    if not company_name:
        overall_status = "NEEDS_REVIEW"
    elif (
        email_status in [
            "PERSONAL_EMAIL",
            "DOMAIN_REVIEW_REQUIRED",
            "NOT_PROVIDED"
        ]
        or search_status != "SUCCESS"
    ):
        overall_status = "NEEDS_REVIEW"
    else:
        overall_status = "PENDING_VERIFICATION"

    return {
        "overall_status": overall_status,
        "company_status": "UNVERIFIED",
        "recruiter_status": "NOT_CONFIRMED",
        "email_status": email_status,
        "matching_public_profiles": matching_profiles,
        "issues_found": issues,
        "final_message": (
            "Additional verification is required before trusting "
            "this internship offer. Public search results and "
            "email-domain similarity are not proof of authenticity."
        )
    }


def verify_company(
    company_name="",
    recruiter_name="",
    recruiter_email="",
    contact_info=""
):

    evidence = []
    missing_information = []

    company_name = (company_name or "").strip()
    recruiter_name = (recruiter_name or "").strip()
    recruiter_email = (recruiter_email or "").strip()
    contact_info = (contact_info or "").strip()

    # 1. Company information
    if company_name:
        evidence.append(
            f"Company name provided: {company_name}"
        )
        verification_status = "UNVERIFIED"
    else:
        missing_information.append("Company name")
        verification_status = "NEEDS_REVIEW"

    # 2. Recruiter information
    if recruiter_name:
        evidence.append(
            f"Recruiter name provided: {recruiter_name}"
        )
    else:
        missing_information.append("Recruiter name")

    # 3. Email format
    email_format_valid = bool(
        re.fullmatch(
            r"[^@\s]+@[^@\s]+\.[^@\s]+",
            recruiter_email
        )
    )

    if recruiter_email and email_format_valid:
        evidence.append("Recruiter email format appears valid.")
    elif recruiter_email:
        evidence.append("Recruiter email format appears invalid.")
    else:
        missing_information.append("Recruiter email")

    # 4. Email domain
    email_domain_check = check_email_domain(
        company_name,
        recruiter_email
    )

    # 5. Contact information
    if contact_info:
        evidence.append(
            "Additional recruiter contact information was provided."
        )
    else:
        missing_information.append("Recruiter contact information")

    # 6. Public search
    public_search = search_public_information(
        company_name=company_name,
        recruiter_name=recruiter_name
    )

    search_results = public_search.get("results", [])

    # 7. Recruiter identity matching
    recruiter_identity_check = check_recruiter_search_results(
        recruiter_name,
        company_name,
        search_results
    )

    if email_domain_check["status"] == "PERSONAL_EMAIL":
        evidence.append(
            "Recruiter is using a personal email provider."
        )

    elif email_domain_check["status"] == "DOMAIN_REVIEW_REQUIRED":
        evidence.append(
            "Recruiter email domain needs independent verification."
        )

    elif email_domain_check["status"] == "POSSIBLE_DOMAIN_MATCH":
        evidence.append(
            "Recruiter email domain has a possible company-name match."
        )

    if recruiter_identity_check["matching_results"]:
        evidence.append(
            "Public search results mention both the recruiter "
            "and company name, but identity is not confirmed."
        )

    # 8. Final verification summary
    verification_summary = create_verification_summary(
        company_name,
        email_domain_check,
        recruiter_identity_check,
        public_search
    )

    recruiter_status = (
        "INFORMATION_PROVIDED"
        if recruiter_name or recruiter_email or contact_info
        else "NOT_PROVIDED"
    )

    return {
        "verification_status": verification_status,
        "verification_summary": verification_summary,
        "company_name": company_name or None,
        "recruiter_verification": recruiter_status,
        "email_domain_check": email_domain_check,
        "recruiter_identity_check": recruiter_identity_check,
        "evidence": evidence,
        "missing_information": missing_information,
        "public_search": public_search,
        "note": (
            "These checks are preliminary. Company and recruiter "
            "authenticity have not been independently established."
        )
    }
