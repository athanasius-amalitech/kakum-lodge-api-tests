package com.amalitech.kakumlodge.support;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;

import com.amalitech.kakumlodge.support.SpecGaps.Field;
import com.amalitech.kakumlodge.support.SpecGaps.UndocumentedResponse;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@Epic("Test suite self-checks")
@Feature("Known gaps in the spec")
@DisplayName("Known gaps in the spec")
class SpecGapsTest {

    private final OpenApiContract contract = OpenApiContract.agreed();

    @Test
    @DisplayName("every optional or nullable field listed still exists in the contract")
    void listedFieldsExist() {
        List<Field> unknown =
                Stream.concat(SpecGaps.OPTIONAL_FIELDS.stream(), SpecGaps.NULLABLE_FIELDS.stream())
                        .filter(field -> !contract.hasField(field.schema(), field.name()))
                        .toList();

        assertThat("Listed fields that the contract does not have", unknown, empty());
    }

    @Test
    @DisplayName("every operation listed exists, and its status is still undocumented")
    void listedResponsesAreStillUndocumented() {
        List<UndocumentedResponse> outdated = SpecGaps.UNDOCUMENTED_RESPONSES.stream()
                .filter(gap -> !contract.hasOperation(gap.method(), gap.path())
                        || contract.documents(gap.method(), gap.path(), gap.status()))
                .toList();

        assertThat("Listed gaps that are no longer gaps", outdated, empty());
    }
}
