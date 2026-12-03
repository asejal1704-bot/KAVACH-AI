
def get_required_information(risk_level):
    """
    Returns the additional information required
    based on the internship risk level.
    """

    risk_level = (risk_level or "").upper()

    if risk_level == "LOW":
        return {
            "risk_level": "LOW",
            "message": "Basic information is sufficient for now.",
            "required_fields": [
                "company_name",
                "internship_role",
                "offer_text"
            ],
            "additional_questions": []
        }

    elif risk_level == "MEDIUM":
        return {
            "risk_level": "MEDIUM",
            "message": (
                "Some suspicious indicators were detected. "
                "Please provide additional details for verification."
            ),
            "required_fields": [
                "company_name",
                "internship_role",
                "offer_text",
                "recruiter_name",
                "recruiter_email"
            ],
            "additional_questions": [
                "Did the recruiter contact you through an official company email?",
                "Were you promised guaranteed selection?",
                "Were you asked to pay any amount?"
            ]
        }

    elif risk_level == "HIGH":
        return {
            "risk_level": "HIGH",
            "message": (
                "Multiple suspicious indicators were detected. "
                "Additional information is recommended before proceeding."
            ),
            "required_fields": [
                "company_name",
                "internship_role",
                "offer_text",
                "recruiter_name",
                "recruiter_email",
                "contact_info"
            ],
            "additional_questions": [
                "Were you asked to pay a registration, training or security fee?",
                "Were you promised guaranteed selection without an interview?",
                "Did the recruiter pressure you to make an immediate decision?",
                "Did you receive an official offer letter?",
                "What contact method did the recruiter use?"
            ]
        }

    return {
        "risk_level": "UNKNOWN",
        "message": "Risk level could not be determined.",
        "required_fields": [],
        "additional_questions": []
    }
