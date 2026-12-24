package com.amalitech.kakumlodge.support;

import com.amalitech.kakumlodge.support.SpecGaps.UndocumentedResponse;
import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;
import java.util.List;

/** Checks every response the suite receives against the agreed contract. */
final class ContractFilter implements Filter {

    @Override
    public Response filter(FilterableRequestSpecification request,
            FilterableResponseSpecification expected, FilterContext context) {
        Response response = context.next(request, expected);
        String method = request.getMethod();
        String path = request.getUserDefinedPath();
        int status = response.statusCode();
        List<String> violations = violations(method, path, status, response.asString());
        if (!violations.isEmpty()) {
            throw new AssertionError("%s %s answered %d and broke the contract:%n%s".formatted(
                    method, path, status, String.join(System.lineSeparator(), violations)));
        }
        return response;
    }

    private static List<String> violations(String method, String path, int status, String body) {
        OpenApiContract contract = OpenApiContract.agreed();
        if (contract.documents(method, path, status)) {
            return contract.violations(method, path, status, body);
        }
        if (SpecGaps.UNDOCUMENTED_RESPONSES.contains(
                new UndocumentedResponse(method, path, status))) {
            return contract.errorBodyViolations(body);
        }
        return List.of("the contract does not list this status. Body: "
                + OpenApiContract.excerpt(body));
    }
}
