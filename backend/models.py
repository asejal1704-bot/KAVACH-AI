
from sqlalchemy import Column, Integer, String, Text, DateTime
from datetime import datetime, timezone

from database import Base


class ScanHistory(Base):

    __tablename__ = "scan_history"

    id = Column(Integer, primary_key=True, index=True)

    url = Column(String(1000), nullable=True)

    company_name = Column(String(255), nullable=True)

    internship_role = Column(String(255), nullable=True)

    offer_text = Column(Text, nullable=True)

    recruiter_details = Column(Text, nullable=True)

    risk_score = Column(Integer, nullable=False)

    risk_level = Column(String(20), nullable=False)

    warnings = Column(Text, nullable=True)

    recommendation = Column(Text, nullable=True)

    verification_result = Column(Text, nullable=True)

    information_requirements = Column(Text, nullable=True)

    scanned_at = Column(
        DateTime(timezone=True),
        default=lambda: datetime.now(timezone.utc),
        nullable=False
    )
