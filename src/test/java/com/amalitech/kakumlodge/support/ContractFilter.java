package com.amalitech.kakumlodge.support;

import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;
import java.util.List;
import java.util.Set;

/** Checks every response the suite receives against the agreed contract. */
final class ContractFilter implements Filter {

    // The API answers these with a correct ApiError, but its spec does not list them.
    private static final Set<String> KNOWN_SPEC_GAPS = Set.of(
            "DELETE /api/bookings/{id} 400",
            "DELETE /api/cabins/{id} 400",
            "GET /api/bookings/{id}/history 400");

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
        if (KNOWN_SPEC_GAPS.contains("%s %s %d".formatted(method, path, status))) {
            return contract.errorBodyViolations(body);
        }
        return List.of("the contract does not list this status. Body: " + body);
    }
}
