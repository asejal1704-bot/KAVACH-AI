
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
    Explainable rule-based preliminary risk analysis.
    This engine does not prove that an offer is genuine or fraudulent.
    """

    risk_score = 0
    warnings = []
    positive_signals = []

    text = f"{offer_text} {recruiter_details}".lower()
    company = company_name.strip()

    def add_warning(points, message):
        nonlocal risk_score

        if message not in warnings:
            risk_score += points
            warnings.append(message)

    # 1. URL analysis
    if url:
        try:
            parsed = urlparse(
                url if "://" in url else "https://" + url
            )
            hostname = (parsed.hostname or "").lower()

            if not hostname or "." not in hostname:
                add_warning(
                    20,
                    "The supplied URL appears invalid."
                )

            if parsed.scheme.lower() == "http":
                add_warning(
                    10,
                    "The URL does not use HTTPS."
                )

            if hostname and re.search(r"\d{5,}", hostname):
                add_warning(
                    15,
                    "The domain contains an unusual long number sequence."
                )

            if hostname and any(
                word in hostname
                for word in [
                    "internship-guaranteed",
                    "free-stipend",
                    "job-offer"
                ]
            ):
                add_warning(
                    15,
                    "The domain contains potentially misleading recruitment terms."
                )

        except Exception:
            add_warning(
                20,
                "The URL could not be analysed."
            )

    # 2. Upfront payment indicators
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

    if any(re.search(pattern, text) for pattern in payment_patterns):
        add_warning(
            35,
            "The offer mentions an upfront payment, registration fee, security deposit or similar charge."
        )

    # 3. Guaranteed selection / no interview
    guarantee_patterns = [
        r"guaranteed\s+selection",
        r"100\s*%\s*selection",
        r"no\s+interview\s+(?:required|needed)",
        r"without\s+(?:any\s+)?interview",
        r"direct\s+selection",
        r"job\s+guaranteed",
        r"guaranteed\s+(?:job|internship|placement)",
        r"selected\s+(?:immediately|directly|without)"
    ]

    if any(re.search(pattern, text) for pattern in guarantee_patterns):
        add_warning(
            20,
            "The offer makes unusually strong guaranteed-selection claims or promises selection without a proper interview."
        )

    # 4. Unrealistic stipend indicators
    stipend_patterns = [
        r"\b\d+\s*lakh[s]?\s*(?:per month|/month|monthly)\b",
        r"\b\d+\s*(?:crore|crores)\s*(?:per month|/month|monthly)\b",
        r"\b\d{6,}\s*(?:inr|rs\.?|rupees)?\s*(?:per month|/month|monthly)\b",
        r"extremely\s+high\s+stipend",
        r"unlimited\s+(?:monthly\s+)?stipend",
        r"huge\s+(?:monthly\s+)?stipend"
    ]

    if any(re.search(pattern, text) for pattern in stipend_patterns):
        add_warning(
            20,
            "The advertised stipend appears unusually high or unrealistic and should be independently verified."
        )

    # 5. Urgency and pressure tactics
    urgency_patterns = [
        r"limited\s+seats",
        r"apply\s+immediately",
        r"only\s+today",
        r"offer\s+expires\s+today",
        r"pay\s+now",
        r"urgent\s+payment",
        r"within\s+\d+\s*(?:minutes?|hours?)",
        r"expires?\s+in\s+\d+\s*(?:minutes?|hours?)",
        r"last\s+chance",
        r"act\s+fast",
        r"immediate\s+payment"
    ]

    if any(re.search(pattern, text) for pattern in urgency_patterns):
        add_warning(
            10,
            "The offer uses urgency or pressure-based language to encourage quick action."
        )

    # 6. Sensitive information requests
    sensitive_patterns = [
        r"(?:send|share|submit|provide|upload).{0,50}(?:bank\s+details|bank\s+account|account\s+number)",
        r"(?:send|share|submit|provide|upload).{0,50}(?:aadhaar|pan\s+card|identity\s+documents?|id\s+proof)",
        r"(?:send|share|submit|provide|upload).{0,50}(?:otp|password|pin)",
        r"bank\s+details.{0,40}(?:required|immediately|now)",
        r"identity\s+documents?.{0,40}(?:required|immediately|now)"
    ]

    if any(re.search(pattern, text) for pattern in sensitive_patterns):
        add_warning(
            25,
            "The offer requests sensitive personal or financial information. Do not share such details without independently verifying the organisation and necessity."
        )

    # 7. Unusual contact channel
    contact_patterns = [
        r"whatsapp\s+only",
        r"telegram\s+only",
        r"personal\s+whatsapp",
        r"contact\s+through\s+telegram\s+only"
    ]

    if any(re.search(pattern, text) for pattern in contact_patterns):
        add_warning(
            10,
            "The recruiter appears to rely on an unofficial or limited contact channel. Verify through the company's independently found official contact details."
        )

    # 8. Missing information
    if not company:
        add_warning(
            10,
            "Company name was not provided for verification."
        )

    if not recruiter_details.strip():
        warnings.append("Recruiter details were not provided.")

    if not offer_text.strip():
        warnings.append("Internship description was not provided.")

    # 9. Final score and risk classification
    risk_score = min(risk_score, 100)

    if risk_score >= 50:
        risk_level = "HIGH"
        recommendation = (
            "Do not pay money or share sensitive personal or financial "
            "information. Independently verify the company and recruiter "
            "before proceeding."
        )

    elif risk_score >= 20:
        risk_level = "MEDIUM"
        recommendation = (
            "Verify the company and offer details independently "
            "before proceeding."
        )

    else:
        risk_level = "LOW"
        recommendation = (
            "No configured warning indicators were found. "
            "This does not guarantee safety."
        )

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
        "detection_method": "Explainable rule-based analysis (improved initial version)",
        "important_note": (
            "This is a preliminary assessment, not proof that an internship "
            "is genuine or fraudulent."
        )
    }
