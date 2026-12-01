-- Spring Boot 4 / Spring Batch 6 changes for databases created by an earlier version. New databases are skipped:
-- every step checks that the old object is there first.
DO $$
BEGIN
    -- 1. spring-batch-core's migration/6.0/migration-postgresql.sql:
    --        ALTER SEQUENCE BATCH_JOB_SEQ RENAME TO BATCH_JOB_INSTANCE_SEQ;
    --    spring.batch.jdbc.initialize-schema=always may already have created an empty BATCH_JOB_INSTANCE_SEQ
    --    (it ignores the errors of the CREATE TABLE statements, but CREATE SEQUENCE succeeds). The new sequence
    --    would then hand out JOB_INSTANCE_IDs that already exist, so it is moved past the old one instead.
    IF to_regclass('batch_job_seq') IS NOT NULL THEN
        IF to_regclass('batch_job_instance_seq') IS NULL THEN
            ALTER SEQUENCE BATCH_JOB_SEQ RENAME TO BATCH_JOB_INSTANCE_SEQ;
        ELSE
            PERFORM setval('batch_job_instance_seq',
                           GREATEST((SELECT last_value FROM batch_job_seq),
                                    (SELECT COALESCE(max(JOB_INSTANCE_ID), 0) FROM BATCH_JOB_INSTANCE),
                                    (SELECT last_value FROM batch_job_instance_seq)));
            DROP SEQUENCE BATCH_JOB_SEQ;
        END IF;
    END IF;

    -- 2. Not in the official script: Batch 6 made JobParameter a record, and JOB_KEY is the MD5 of its
    --    toString() ("JobParameter{name='date', value=2026-01-15, type=class java.lang.String, identifying=true}"
    --    per identifying parameter, sorted by name). Batch 5 used "date={value=..., type=..., identifying=true};".
    --    Without this, instances created by the 3.5 version are not found: a report date that already completed
    --    runs again instead of failing with JobInstanceAlreadyCompleteException. Recomputing is idempotent.
    --    As in V3, StockFlow only ever used String parameters (the report date).
    IF to_regclass('batch_job_instance') IS NOT NULL AND to_regclass('batch_job_execution_params') IS NOT NULL THEN
        UPDATE BATCH_JOB_INSTANCE i
        SET JOB_KEY = k.new_key
        FROM (SELECT e.JOB_INSTANCE_ID,
                     md5(string_agg('JobParameter{name=''' || p.PARAMETER_NAME || ''', value=' || p.PARAMETER_VALUE
                                        || ', type=class ' || p.PARAMETER_TYPE || ', identifying=true}',
                                    '' ORDER BY p.PARAMETER_NAME COLLATE "C")) AS new_key
              FROM BATCH_JOB_EXECUTION e
                       JOIN BATCH_JOB_EXECUTION_PARAMS p ON p.JOB_EXECUTION_ID = e.JOB_EXECUTION_ID
              WHERE p.IDENTIFYING = 'Y'
                AND e.JOB_EXECUTION_ID = (SELECT min(e2.JOB_EXECUTION_ID)
                                          FROM BATCH_JOB_EXECUTION e2
                                          WHERE e2.JOB_INSTANCE_ID = e.JOB_INSTANCE_ID)
              GROUP BY e.JOB_INSTANCE_ID) k
        WHERE i.JOB_INSTANCE_ID = k.JOB_INSTANCE_ID;
    END IF;
END
$$;
