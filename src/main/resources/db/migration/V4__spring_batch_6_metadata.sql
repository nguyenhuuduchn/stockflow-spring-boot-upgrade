-- Spring Boot 4 / Spring Batch 6 changes to the BATCH_* metadata, for databases used by the 3.5 version
-- (Spring Batch 5). New databases are skipped: the block only runs while the Batch 5 sequence exists.
DO $$
BEGIN
    IF EXISTS (SELECT 1
               FROM information_schema.sequences
               WHERE sequence_schema = current_schema()
                 AND sequence_name = 'batch_job_seq') THEN

        -- spring-batch-core migration/6.0/migration-postgresql.sql renames BATCH_JOB_SEQ.
        -- spring.batch.jdbc.initialize-schema may already have created an empty BATCH_JOB_INSTANCE_SEQ
        -- (starting at 1, which would hand out ids that already exist); drop it so the old one is kept.
        DROP SEQUENCE IF EXISTS BATCH_JOB_INSTANCE_SEQ;
        ALTER SEQUENCE BATCH_JOB_SEQ RENAME TO BATCH_JOB_INSTANCE_SEQ;

        -- Not in the official script: Batch 6 computes JOB_KEY as the md5 of the concatenated
        -- JobParameter.toString() of the identifying parameters, sorted by name:
        --   JobParameter{name='date', value=2026-12-01, type=class java.lang.String, identifying=true}
        -- Without this, a report date that already completed on 3.5 would not be recognised.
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
