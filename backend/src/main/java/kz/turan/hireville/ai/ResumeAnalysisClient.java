package kz.turan.hireville.ai;

public interface ResumeAnalysisClient {

    AiDTO.MetadataResponse extractMetadata(AiDTO.MetadataRequest request);

    AiDTO.EvaluationResponse evaluate(AiDTO.EvaluationRequest request);
}