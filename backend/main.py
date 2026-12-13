

import json
import os
import re

from urllib.parse import urlparse

from fastapi import FastAPI, Depends, HTTPException
from pydantic import BaseModel, Field, field_validator
from sqlalchemy.orm import Session
from fastapi.middleware.cors import CORSMiddleware

from detector import analyze_internship
from verification import verify_company
from risk_questions import get_required_information
from database import Base, engine, get_db
from models import ScanHistory
from page_extractor import extract_page_information


Base.metadata.create_all(bind=engine)


app = FastAPI(
    title="KAVACH API",
    description="AI-Powered Internship Fraud Detection and Alert System",
    version="1.4.0"
)


# CORS CONFIGURATION
frontend_urls = os.getenv("FRONTEND_URL", "")

allowed_origins = [
    "http://localhost:5173"
]

allowed_origins.extend(
    url.strip().rstrip("/")
    for url in frontend_urls.split(",")
    if url.strip()
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=allowed_origins,
    allow_origin_regex=r"https://.*\.vercel\.app|chrome-extension://[a-p]{32}",
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)


class ExtractRequest(BaseModel):
    url: str = Field(..., max_length=1000)

    @field_validator("url")
    @classmethod
    def validate_url(cls, value):
        value = value.strip()

        parsed = urlparse(
            value if "://" in value else "https://" + value
        )

        if (
            parsed.scheme not in ["http", "https"]
            or not parsed.hostname
            or "." not in parsed.hostname
        ):
            raise ValueError("Please provide a valid website URL.")

        return value


class InternshipRequest(BaseModel):
    url: str = Field(default="", max_length=1000)
    company_name: str = Field(default="", max_length=255)
    internship_role: str = Field(default="", max_length=255)
    offer_text: str = Field(default="", max_length=10000)
    recruiter_details: str = Field(default="", max_length=3000)
    recruiter_name: str = Field(default="", max_length=255)
    recruiter_email: str = Field(default="", max_length=255)
    contact_info: str = Field(default="", max_length=1000)

    @field_validator("url")
    @classmethod
    def validate_url(cls, value):
        value = value.strip()

        if not value:
            return value

        parsed = urlparse(
            value if "://" in value else "https://" + value
        )

        if (
            parsed.scheme not in ["http", "https"]
            or not parsed.hostname
            or "." not in parsed.hostname
        ):
            raise ValueError("Please provide a valid website URL.")

        return value

    @field_validator("recruiter_email")
    @classmethod
    def validate_email(cls, value):
        value = value.strip()

        if value and not re.fullmatch(
            r"[^@\s]+@[^@\s]+\.[^@\s]+",
            value
        ):
            raise ValueError("Please provide a valid email address.")

        return value


def get_safety_actions(risk_level):

    risk_level = (risk_level or "").upper()

    if risk_level == "LOW":
        return {
            "risk_level": "LOW",
            "priority": "ROUTINE_CHECKS",
            "actions": [
                "Check the company's official website and careers page.",
                "Verify that the internship role exists through an independent company channel.",
                "Confirm the recruiter details before sharing personal information.",
                "Read the offer letter and internship terms carefully."
            ],
            "avoid": [
                "Do not share passwords, OTPs or banking credentials.",
                "Do not assume that a LOW risk score guarantees safety."
            ]
        }

    elif risk_level == "MEDIUM":
        return {
            "risk_level": "MEDIUM",
            "priority": "VERIFY_BEFORE_PROCEEDING",
            "actions": [
                "Independently verify the company through its official website.",
                "Contact the company using contact details found independently.",
                "Check whether the recruiter's email domain matches an official company domain.",
                "Request a formal offer letter and verify its details.",
                "Review every warning identified in the KAVACH report."
            ],
            "avoid": [
                "Do not pay registration, training or security fees without independent verification.",
                "Do not share sensitive personal or financial information.",
                "Do not rush because of an urgent deadline."
            ]
        }

    elif risk_level == "HIGH":
        return {
            "risk_level": "HIGH",
            "priority": "STOP_AND_VERIFY",
            "actions": [
                "Pause the application process until the suspicious indicators are investigated.",
                "Contact the company through an independently located official channel.",
                "Verify the recruiter, internship role and offer letter separately.",
                "Preserve the offer message and relevant communication as evidence.",
                "If money or sensitive information has already been shared, contact the relevant bank or cybercrime reporting service."
            ],
            "avoid": [
                "Do not make any payment.",
                "Do not share passwords, OTPs, banking credentials or identity documents.",
                "Do not click additional suspicious links.",
                "Do not trust guaranteed-selection claims without independent verification."
            ]
        }

    return {
        "risk_level": "UNKNOWN",
        "priority": "MANUAL_REVIEW",
        "actions": [
            "Provide the required internship information and perform independent verification."
        ],
        "avoid": [
            "Do not share sensitive information until the offer is verified."
        ]
    }


@app.get("/")
def home():
    return {
        "application": "KAVACH",
        "message": "Welcome to KAVACH!",
        "status": "Backend is running successfully",
        "purpose": "Internship Fraud Detection"
    }


@app.get("/health")
def health_check():
    return {
        "status": "healthy",
        "application": "KAVACH"
    }


@app.post("/extract")
def extract_page(request: ExtractRequest):
    try:
        result = extract_page_information(request.url)
        return result

    except Exception:
        raise HTTPException(
            status_code=500,
            detail="Could not extract webpage information."
        )


@app.post("/analyze")
def analyze(
    request: InternshipRequest,
    db: Session = Depends(get_db)
):
    try:
        verification_result = verify_company(
            company_name=request.company_name,
            recruiter_name=request.recruiter_name,
            recruiter_email=request.recruiter_email,
            contact_info=request.contact_info
        )

        result = analyze_internship(
            url=request.url,
            company_name=request.company_name,
            offer_text=request.offer_text,
            recruiter_details=request.recruiter_details,
            verification_result=verification_result
        )

        information_requirements = get_required_information(
            result["risk_level"]
        )

        safety_actions = get_safety_actions(
            result["risk_level"]
        )

        analysis = ScanHistory(
            url=request.url,
            company_name=request.company_name,
            internship_role=request.internship_role,
            offer_text=request.offer_text,
            recruiter_details=request.recruiter_details,
            risk_score=result["risk_score"],
            risk_level=result["risk_level"],
            warnings=json.dumps(result["warnings"]),
            recommendation=result["recommendation"],
            verification_result=json.dumps(verification_result),
            information_requirements=json.dumps(
                information_requirements
            )
        )

        db.add(analysis)
        db.commit()
        db.refresh(analysis)

        return {
            "application": "KAVACH",
            "scan_id": analysis.id,
            "risk_analysis": result,
            "company_verification": verification_result,
            "information_requirements": information_requirements,
            "actionable_next_steps": safety_actions,
            "saved_to_history": True
        }

    except Exception:
        db.rollback()

        raise HTTPException(
            status_code=500,
            detail="An unexpected error occurred during internship analysis."
        )


@app.get("/history")
def get_scan_history(
    db: Session = Depends(get_db)
):
    scans = (
        db.query(ScanHistory)
        .order_by(ScanHistory.id.desc())
        .all()
    )

    history = []

    for scan in scans:
        history.append({
            "id": scan.id,
            "url": scan.url,
            "company_name": scan.company_name,
            "internship_role": scan.internship_role,
            "risk_score": scan.risk_score,
            "risk_level": scan.risk_level,
            "warnings": json.loads(scan.warnings or "[]"),
            "recommendation": scan.recommendation,
            "verification_result": json.loads(
                scan.verification_result or "{}"
            ),
            "information_requirements": json.loads(
                scan.information_requirements or "{}"
            ),
            "scanned_at": (
                scan.scanned_at.isoformat()
                if scan.scanned_at else None
            )
        })

    return {
        "total_scans": len(history),
        "history": history
    }


@app.get("/history/{scan_id}")
def get_single_scan(
    scan_id: int,
    db: Session = Depends(get_db)
):
    scan = db.query(ScanHistory).filter(
        ScanHistory.id == scan_id
    ).first()

    if not scan:
        raise HTTPException(
            status_code=404,
            detail="Scan not found"
        )

    risk_warnings = json.loads(scan.warnings or "[]")

    verification = json.loads(
        scan.verification_result or "{}"
    )

    information = json.loads(
        scan.information_requirements or "{}"
    )

    safety_actions = get_safety_actions(
        scan.risk_level
    )

    return {
        "application": "KAVACH",
        "report_title": "Internship Safety Assessment Report",

        "scan_details": {
            "scan_id": scan.id,
            "scanned_at": (
                scan.scanned_at.isoformat()
                if scan.scanned_at else None
            )
        },

        "internship_details": {
            "company_name": scan.company_name,
            "internship_role": scan.internship_role,
            "internship_url": scan.url,
            "offer_description": scan.offer_text,
            "recruiter_details": scan.recruiter_details
        },

        "risk_analysis": {
            "risk_score": scan.risk_score,
            "risk_level": scan.risk_level,
            "warnings": risk_warnings,
            "recommendation": scan.recommendation
        },

        "company_verification": verification,

        "information_requirements": information,

        "actionable_next_steps": safety_actions,

        "student_safety_guidance": [
            "Never pay registration, training or security fees without independent verification.",
            "Do not share passwords, OTPs or banking credentials.",
            "Verify the recruiter through the company's independently located official website or contact channel.",
            "Do not trust an internship offer only because a public profile or search result exists."
        ],

        "important_disclaimer": (
            "This report provides a preliminary automated assessment. "
            "It does not guarantee that an internship is genuine or fraudulent."
        )
    }
