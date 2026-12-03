
import re
from urllib.parse import urlparse


def analyze_internship(
    url="",
    company_name="",
    offer_text="",
    recruiter_details=""
):
    """
    KAVACH Internship Fraud Detection Engine.
    This first version uses explainable rules.
    It does not claim that an offer is definitely fraudulent.
    """

    risk_score = 0
    warnings = []
    positive_signals = []

    text = f"{offer_text} {recruiter_details}".lower()
    company = company_name.strip()

    # 1. URL analysis
    if url:
        try:
            parsed = urlparse(url if "://" in url else "https://" + url)
            hostname = (parsed.hostname or "").lower()

            if not hostname or "." not in hostname:
                risk_score += 20
                warnings.append("The supplied URL appears invalid.")

            if parsed.scheme == "http":
                risk_score += 10
                warnings.append("The URL does not use HTTPS.")

            if hostname and re.search(r"\d{5,}", hostname):
                risk_score += 15
                warnings.append("The domain contains an unusual long number sequence.")

            if hostname and any(
                word in hostname
                for word in ["internship-guaranteed", "free-stipend", "job-offer"]
            ):
                risk_score += 15
                warnings.append("The domain contains potentially misleading recruitment terms.")

        except Exception:
            risk_score += 20
            warnings.append("The URL could not be analysed.")

    # 2. Upfront payment indicators
    payment_patterns = [
        r"registration fee",
        r"pay.*(?:fee|amount)",
        r"security deposit",
        r"training fee",
        r"processing fee",
        r"refundable fee",
        r"payment.*required",
        r"deposit.*required"
    ]

    if any(re.search(pattern, text) for pattern in payment_patterns):
        risk_score += 35
        warnings.append(
            "The offer mentions an upfront payment, registration fee, "
            "security deposit or similar charge."
        )

    # 3. Guaranteed selection indicators
    guarantee_patterns = [
        r"guaranteed selection",
        r"100% selection",
        r"no interview required",
        r"direct selection",
        r"job guaranteed"
    ]

    if any(re.search(pattern, text) for pattern in guarantee_patterns):
        risk_score += 20
        warnings.append("The offer makes unusually strong guaranteed-selection claims.")

    # 4. Unrealistic stipend indicators
    stipend_patterns = [
        r"\b\d+\s*lakh[s]?\s*(?:per month|/month|monthly)\b",
        r"\b\d+\s*(?:crore|crores)\s*(?:per month|/month|monthly)\b",
        r"\b\d{6,}\s*(?:inr|rs\.?|rupees)?\s*(?:per month|/month|monthly)\b"
    ]

    if any(re.search(pattern, text) for pattern in stipend_patterns):
        risk_score += 20
        warnings.append(
            "The advertised monthly stipend appears unusually high "
            "and should be independently verified."
        )

    # 5. Urgency and pressure tactics
    urgency_patterns = [
        r"limited seats",
        r"apply immediately",
        r"only today",
        r"offer expires today",
        r"pay now",
        r"urgent payment"
    ]

    if any(re.search(pattern, text) for pattern in urgency_patterns):
        risk_score += 10
        warnings.append("The offer uses urgency or pressure-based language.")

    # 6. Missing information
    if not company:
        risk_score += 10
        warnings.append("Company name was not provided for verification.")

    if not recruiter_details.strip():
        warnings.append("Recruiter details were not provided.")

    if not offer_text.strip():
        warnings.append("Internship description was not provided.")

    # 7. Risk classification
    risk_score = min(risk_score, 100)

    if risk_score >= 50:
        risk_level = "HIGH"
        recommendation = "Avoid sharing money or personal information until verified."
    elif risk_score >= 20:
        risk_level = "MEDIUM"
        recommendation = "Verify the company and offer details independently."
    else:
        risk_level = "LOW"
        recommendation = "No configured warning indicators were found. This does not guarantee safety."

    if not warnings:
        positive_signals.append(
            "No configured suspicious indicators were detected in the supplied details."
        )

    return {
        "risk_score": risk_score,
        "risk_level": risk_level,
        "warnings": warnings,
        "positive_signals": positive_signals,
        "recommendation": recommendation,
        "detection_method": "Explainable rule-based analysis (initial version)",
        "important_note": (
            "This is a preliminary assessment, not proof that an internship "
            "is genuine or fraudulent."
        )
    }
