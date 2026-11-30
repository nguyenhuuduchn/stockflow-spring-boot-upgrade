-- Spring Boot 3 / Spring Batch 5 changed the BATCH_* metadata tables.
-- spring.batch.jdbc.initialize-schema only creates missing tables, it never upgrades existing ones, so
-- databases created by the 2.7 version (Spring Batch 4) are migrated here. New databases are skipped:
-- the block only runs when the Batch 4 column KEY_NAME is present.
-- Statements below follow spring-batch-core's migration/5.0/migration-postgresql.sql.
DO $$
BEGIN
    IF EXISTS (SELECT 1
               FROM information_schema.columns
               WHERE table_schema = current_schema()
                 AND table_name = 'batch_job_execution_params'
                 AND column_name = 'key_name') THEN

        ALTER TABLE BATCH_STEP_EXECUTION ADD CREATE_TIME TIMESTAMP NOT NULL DEFAULT '1970-01-01 00:00:00';
        ALTER TABLE BATCH_STEP_EXECUTION ALTER COLUMN START_TIME DROP NOT NULL;

        ALTER TABLE BATCH_JOB_EXECUTION_PARAMS DROP COLUMN DATE_VAL;
        ALTER TABLE BATCH_JOB_EXECUTION_PARAMS DROP COLUMN LONG_VAL;
        ALTER TABLE BATCH_JOB_EXECUTION_PARAMS DROP COLUMN DOUBLE_VAL;
        ALTER TABLE BATCH_JOB_EXECUTION_PARAMS ALTER COLUMN TYPE_CD TYPE VARCHAR(100);
        ALTER TABLE BATCH_JOB_EXECUTION_PARAMS RENAME TYPE_CD TO PARAMETER_TYPE;
        ALTER TABLE BATCH_JOB_EXECUTION_PARAMS ALTER COLUMN KEY_NAME TYPE VARCHAR(100);
        ALTER TABLE BATCH_JOB_EXECUTION_PARAMS RENAME KEY_NAME TO PARAMETER_NAME;
        ALTER TABLE BATCH_JOB_EXECUTION_PARAMS ALTER COLUMN STRING_VAL TYPE VARCHAR(2500);
        ALTER TABLE BATCH_JOB_EXECUTION_PARAMS RENAME STRING_VAL TO PARAMETER_VALUE;

        -- Not in the official script: Batch 5 stores the parameter type as a Java class name, Batch 4 used
        -- type codes. StockFlow only ever used String parameters (the report date).
        UPDATE BATCH_JOB_EXECUTION_PARAMS SET PARAMETER_TYPE = 'java.lang.String' WHERE PARAMETER_TYPE = 'STRING';

        -- Not in the official script: Batch 5 computes JOB_KEY from JobParameter.toString()
        -- ("name={value=..., type=class ..., identifying=true};" per identifying parameter, sorted by name).
        -- Without this, instances created by Batch 4 are not recognised and a report date that already
        -- completed on 2.7 would run again instead of failing with JobInstanceAlreadyCompleteException.
        UPDATE BATCH_JOB_INSTANCE i
        SET JOB_KEY = k.new_key
        FROM (SELECT e.JOB_INSTANCE_ID,
                     md5(string_agg(p.PARAMETER_NAME || '={value=' || p.PARAMETER_VALUE
                                        || ', type=class ' || p.PARAMETER_TYPE || ', identifying=true};',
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
