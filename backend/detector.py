
import re
from urllib.parse import urlparse


def analyze_internship(
    url,
    company_name="",
    offer_text="",
    recruiter_details="",
    verification_result=None
):
    risk_score = 0
    warnings = []
    positive_signals = []

    text = f"{offer_text} {recruiter_details}".lower()
    url = (url or "").strip()
    company_name = (company_name or "").strip()

    def add_warning(points, message):
        nonlocal risk_score

        if message not in warnings:
            warnings.append(message)
            risk_score += points

    # 1. URL analysis
    if url:
        try:
            parsed_url = urlparse(url)
            domain = parsed_url.netloc.lower().replace("www.", "")

            if parsed_url.scheme != "https":
                add_warning(
                    10,
                    "The website does not use a secure HTTPS connection."
                )

            suspicious_domains = [
                ".xyz", ".top", ".click", ".work",
                ".buzz", ".tk", ".ml", ".ga"
            ]

            if any(domain.endswith(ext) for ext in suspicious_domains):
                add_warning(
                    15,
                    "The website uses a domain extension that deserves extra caution."
                )

            if not domain:
                add_warning(
                    20,
                    "The internship website URL could not be properly verified."
                )

        except Exception:
            add_warning(
                20,
                "The internship website URL could not be properly analyzed."
            )

    # 2. Upfront payment detection
    payment_patterns = [
        r"registration\s+fee",
        r"pay.{0,60}(?:fee|amount|money)",
        r"security\s+deposit",
        r"training\s+fee",
        r"processing\s+fee",
        r"refundable\s+fee",
        r"payment.{0,40}required",
        r"deposit.{0,40}required",
        r"pay\s+(?:rs\.?|inr|₹)?\s*\d+",
        r"upfront\s+payment"
    ]

    def is_negated_payment(match, full_text):
        start = match.start()
        previous_text = full_text[max(0, start - 100):start]

        previous_text = re.split(
            r"[.!?;\n]+",
            previous_text
        )[-1]

        negation_patterns = [
            r"\bno\b",
            r"\bnot\b",
            r"\bnever\b",
            r"\bwithout\b",
            r"\bzero\b",
            r"\bfree\s+of\b",
            r"\bdoes\s+not\s+require\b",
            r"\bdoesn't\s+require\b",
            r"\bis\s+not\s+required\b",
            r"\bisn't\s+required\b",
            r"\bnot\s+required\b",
            r"\bno\s+payment\b"
        ]

        return any(
            re.search(pattern, previous_text)
            for pattern in negation_patterns
        )

    payment_detected = False

    for pattern in payment_patterns:
        for match in re.finditer(pattern, text):
            if not is_negated_payment(match, text):
                payment_detected = True
                break

        if payment_detected:
            break

    if payment_detected:
        add_warning(
            35,
            "The offer mentions an upfront payment, registration fee, security deposit or similar charge."
        )

    # 3. Guaranteed selection
    guarantee_patterns = [
        r"guaranteed\s+selection",
        r"100%\s*guaranteed",
        r"direct\s+selection\s+without\s+interview",
        r"no\s+interview\s+required",
        r"guaranteed\s+job"
    ]

    if any(re.search(pattern, text) for pattern in guarantee_patterns):
        add_warning(
            20,
            "The offer promises guaranteed selection or a job without a proper selection process."
        )

    # 4. Unrealistic stipend
    stipend_patterns = [
        r"(?:rs\.?|inr|₹)\s*50,?000",
        r"(?:rs\.?|inr|₹)\s*75,?000",
        r"(?:rs\.?|inr|₹)\s*1,00,?000",
        r"earn\s+(?:rs\.?|inr|₹)?\s*\d{5,}",
        r"salary\s+up\s+to\s+(?:rs\.?|inr|₹)?\s*\d{5,}"
    ]

    if any(re.search(pattern, text) for pattern in stipend_patterns):
        add_warning(
            20,
            "The advertised stipend or salary appears unusually high and should be verified."
        )

    # 5. Urgency and pressure tactics
    urgency_patterns = [
        r"limited\s+seats",
        r"apply\s+immediately",
        r"last\s+date\s+today",
        r"hurry\s+up",
        r"only\s+\d+\s+seats",
        r"urgent\s+hiring",
        r"act\s+now"
    ]

    if any(re.search(pattern, text) for pattern in urgency_patterns):
        add_warning(
            10,
            "The offer uses urgency or pressure tactics to encourage immediate application."
        )

    # 6. Sensitive information requests
    sensitive_patterns = [
        r"\b(?:otp|one.time.password)\b",
        r"\b(?:atm|debit|credit)\s+card\s+(?:number|details|pin)\b",
        r"\bbank\s+account\s+(?:password|pin)\b",
        r"\bupi\s+pin\b",
        r"\bshare\s+your\s+password\b",
        r"\bpan\s+card\s+(?:photo|details|number)\b"
    ]

    if any(re.search(pattern, text) for pattern in sensitive_patterns):
        add_warning(
            25,
            "The offer requests sensitive personal or financial information."
        )

    # 7. Personal recruiter email
    suspicious_email_patterns = [
        r"@gmail\.com$",
        r"@yahoo\.com$",
        r"@hotmail\.com$",
        r"@outlook\.com$",
        r"@icloud\.com$",
        r"@rediffmail\.com$"
    ]

    email_matches = re.findall(
        r"[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}",
        recruiter_details
    )

    if any(
        re.search(pattern, email, re.IGNORECASE)
        for email in email_matches
        for pattern in suspicious_email_patterns
    ):
        add_warning(
            10,
            "The recruiter is using a personal email provider instead of a clearly identifiable company email."
        )

    # 8. Missing company information
    if not company_name:
        add_warning(
            10,
            "Company information has not been provided."
        )

    # 9. Verification-based assessment
    if verification_result:
        summary = verification_result.get(
            "verification_summary", {}
        )

        company_search = verification_result.get(
            "company_search_check", {}
        )

        recruiter_check = verification_result.get(
            "recruiter_identity_check", {}
        )

        email_check = verification_result.get(
            "email_domain_check", {}
        )

        missing_information = verification_result.get(
            "missing_information", []
        )

        if company_name:
            add_warning(
                10,
                "Company authenticity has not been independently verified."
            )

        if company_search.get("status") == "NO_MATCHING_RESULTS":
            add_warning(
                5,
                "No relevant public company search results were found."
            )

        if recruiter_check.get("status") == "NO_MATCHING_RESULTS":
            add_warning(
                5,
                "No matching public recruiter references were found."
            )

        if email_check.get("status") == "DOMAIN_REVIEW_REQUIRED":
            add_warning(
                5,
                "Recruiter email domain requires independent verification."
            )

        if email_check.get("status") == "NOT_PROVIDED":
            add_warning(
                3,
                "Recruiter email verification is not possible because the email was not provided."
            )

        if missing_information:
            add_warning(
                min(len(missing_information) * 3, 12),
                "Some important company or recruiter information is missing."
            )

    # 10. Positive signals
    if re.search(
        r"\bno\s+registration\s+fee\b|\bno\s+payment\s+required\b|\bwithout\s+any\s+fee\b",
        text
    ):
        positive_signals.append(
            "The offer explicitly states that no registration fee or payment is required."
        )

    if re.search(
        r"\btechnical\s+interview\b|\bonline\s+assessment\b|\bselection\s+process\b",
        text
    ):
        positive_signals.append(
            "The offer mentions a structured selection process."
        )

    if re.search(r"\bofficial\s+offer\s+letter\b", text):
        positive_signals.append(
            "The offer mentions an official offer letter."
        )

    # 11. Risk score limit
    risk_score = min(risk_score, 100)

    # 12. Risk classification
    if risk_score >= 50:
        risk_level = "HIGH"
        recommendation = (
            "Do not proceed without independent verification. "
            "Avoid making payments or sharing sensitive information."
        )

    elif risk_score >= 20:
        risk_level = "MEDIUM"
        recommendation = (
            "Proceed carefully. Verify the company, recruiter and "
            "internship details through official sources."
        )

    else:
        risk_level = "LOW"
        recommendation = (
            "No major warning signs were detected by the current checks. "
            "This does not guarantee that the internship is genuine."
        )

    # 13. Final result
    return {
        "risk_score": risk_score,
        "risk_level": risk_level,
        "warnings": warnings,
        "positive_signals": positive_signals,
        "recommendation": recommendation,
        "detection_method": "Rule-based detection with verification assessment",
        "important_note": (
            "This is a preliminary automated assessment, not proof of "
            "fraud or legitimacy. Always verify internship details "
            "through the company's official website or verified channels."
        )
    }
