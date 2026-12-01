package com.example.stockflow.batch;

import org.junit.jupiter.api.Test;
import org.springframework.batch.core.repository.ExecutionContextSerializer;
import org.springframework.batch.core.repository.dao.JacksonExecutionContextStringSerializer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BatchContextSerializersTest {

    /** Written by Jackson2ExecutionContextStringSerializer on the Spring Boot 3.5 version (Spring Batch 5). */
    private static final String BATCH_5_CONTEXT = "{\"@class\":\"java.util.HashMap\","
            + "\"date\":[\"java.time.LocalDate\",[2026,1,15]],"
            + "\"batch.executed\":true,"
            + "\"lowStockWriter.current.count\":[\"java.lang.Long\",412],"
            + "\"batch.version\":\"5.2.4\","
            + "\"lowStockReader.read.count\":9,"
            + "\"batch.stepType\":\"org.springframework.batch.core.step.item.ChunkOrientedTasklet\","
            + "\"lowStockWriter.written\":[\"java.lang.Long\",9]}";

    private final ExecutionContextSerializer serializer = BatchContextSerializers.jackson2Compatible();

    @Test
    void readsContextWrittenBySpringBatch5() throws Exception {
        Map<String, Object> context = read(serializer, BATCH_5_CONTEXT);

        assertThat(context)
                .containsEntry("date", LocalDate.of(2026, 1, 15))
                .containsEntry("batch.executed", true)
                .containsEntry("lowStockWriter.current.count", 412L)
                .containsEntry("lowStockReader.read.count", 9)
                .containsEntry("lowStockWriter.written", 9L)
                .containsEntry("batch.version", "5.2.4");
    }

    @Test
    void roundTripsKeepingLongValues() throws Exception {
        Map<String, Object> context = new HashMap<>();
        context.put("lowStockWriter.current.count", 412L);
        context.put("lowStockReader.read.count", 9);
        context.put("date", LocalDate.of(2026, 1, 15));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        serializer.serialize(context, out);

        assertThat(read(serializer, out.toString(StandardCharsets.UTF_8))).isEqualTo(context);
    }

    /**
     * Rows written now must stay readable by the 3.5 version (rollback): its Jackson 2 serializer needs the
     * {@code "@class"} property on the root map, which this mapper writes.
     */
    @Test
    void writesTheRootTypeLikeSpringBatch5() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        serializer.serialize(new HashMap<>(Map.of("lowStockWriter.current.count", 412L)), out);

        assertThat(out.toString(StandardCharsets.UTF_8))
                .isEqualTo("{\"@class\":\"java.util.HashMap\",\"lowStockWriter.current.count\":[\"java.lang.Long\",412]}");
    }

    /**
     * Why the custom mapper exists: Batch 6's default Jackson 3 serializer reads the old rows, but turns the type
     * id into a context entry, and does not write the root type id that the 3.5 version needs to read them back.
     */
    @Test
    void defaultBatch6SerializerDoesNotKeepTheOldFormat() throws Exception {
        ExecutionContextSerializer batch6Default = new JacksonExecutionContextStringSerializer();

        assertThat(read(batch6Default, BATCH_5_CONTEXT)).containsEntry("@class", "java.util.HashMap");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        batch6Default.serialize(new HashMap<>(Map.of("lowStockReader.read.count", 9)), out);
        assertThat(out.toString(StandardCharsets.UTF_8)).doesNotContain("@class");
    }

    private static Map<String, Object> read(ExecutionContextSerializer serializer, String json) throws Exception {
        return serializer.deserialize(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }
}
