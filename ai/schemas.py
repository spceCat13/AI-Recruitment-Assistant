from typing import Literal
from pydantic import BaseModel, Field, field_validator


class ErrorResponse(BaseModel):
    code: str
    message: str


class ResumeMetadataRequest(BaseModel):
    resumeText: str = Field(..., min_length=1)

    @field_validator("resumeText")
    @classmethod
    def validate_resume_text(cls, v: str) -> str:
        if not v.strip():
            raise ValueError("resumeText must not be blank")
        return v


class ResumeMetadataResponse(BaseModel):
    candidateName: str | None = None


class CriterionInput(BaseModel):
    id: int
    text: str = Field(..., min_length=1)

    @field_validator("text")
    @classmethod
    def validate_text(cls, v: str) -> str:
        if not v.strip():
            raise ValueError("criterion text must not be blank")
        return v


class EvaluationRequest(BaseModel):
    resumeText: str = Field(..., min_length=1)
    criteria: list[CriterionInput] = Field(..., min_length=1)

    @field_validator("resumeText")
    @classmethod
    def validate_resume_text(cls, v: str) -> str:
        if not v.strip():
            raise ValueError("resumeText must not be blank")
        return v

    @field_validator("criteria")
    @classmethod
    def validate_criteria_unique_ids(cls, criteria: list[CriterionInput]) -> list[CriterionInput]:
        ids = [c.id for c in criteria]
        if len(ids) != len(set(ids)):
            raise ValueError("criteria ids must be unique")
        return criteria


EvaluationStatus = Literal["MATCHED", "NOT_MATCHED", "INSUFFICIENT_DATA"]


class CriterionResult(BaseModel):
    criterionId: int
    status: EvaluationStatus
    explanation: str = Field(..., min_length=1)
    quote: str | None = None


class EvaluationResponse(BaseModel):
    results: list[CriterionResult]