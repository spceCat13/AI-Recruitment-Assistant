package kz.turan.hireville.ai;

import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

public class HttpResumeAnalysisClient implements ResumeAnalysisClient {

    private final RestClient client;

    public HttpResumeAnalysisClient(String baseUrl) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(120));

        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public AiDTO.MetadataResponse extractMetadata(AiDTO.MetadataRequest request) {
        return post("/internal/resume-metadata", request, AiDTO.MetadataResponse.class);
    }

    @Override
    public AiDTO.EvaluationResponse evaluate(AiDTO.EvaluationRequest request) {
        return post("/internal/evaluations", request, AiDTO.EvaluationResponse.class);
    }

    private <T> T post(String path, Object body, Class<T> responseType) {
        return client.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(responseType);
    }
}