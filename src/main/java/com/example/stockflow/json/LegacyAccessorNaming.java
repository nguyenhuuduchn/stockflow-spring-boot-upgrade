package com.example.stockflow.json;

import tools.jackson.databind.cfg.MapperConfig;
import tools.jackson.databind.introspect.AccessorNamingStrategy;
import tools.jackson.databind.introspect.AnnotatedClass;
import tools.jackson.databind.introspect.DefaultAccessorNamingStrategy;

/**
 * Jackson 2 getter/setter naming on Jackson 3.
 * <ul>
 *   <li>Leading capitals are lower-cased as in Jackson 2: {@code getECommerce()} is {@code "ecommerce"} and
 *       {@code getURL()} is {@code "url"}. Jackson 3 keeps them: {@code "ECommerce"}, {@code "URL"}.</li>
 *   <li>A lower-case letter right after {@code get}/{@code set} is accepted again: {@code getxSource()} is
 *       {@code "xSource"}. Jackson 3 does not treat it as a property at all.</li>
 * </ul>
 * {@code spring.jackson.use-jackson2-defaults} does not restore either rule.
 */
public class LegacyAccessorNaming extends DefaultAccessorNamingStrategy.Provider {

    public LegacyAccessorNaming() {
        super(new DefaultAccessorNamingStrategy.Provider().withFirstCharAcceptance(true, false),
                "set", "with", "get", "is");
    }

    @Override
    public AccessorNamingStrategy forPOJO(MapperConfig<?> config, AnnotatedClass cls) {
        return new DefaultAccessorNamingStrategy(config, cls, _setterPrefix, _getterPrefix, _isGetterPrefix,
                _baseNameValidator) {
            @Override
            protected String stdManglePropertyName(String basename, int offset) {
                return legacyMangle(basename, offset);
            }
        };
    }

    /** Same rule as Jackson 2's {@code BeanUtil.legacyManglePropertyName}. */
    static String legacyMangle(String basename, int offset) {
        int end = basename.length();
        if (end == offset) {
            return null;
        }
        char first = basename.charAt(offset);
        if (first == Character.toLowerCase(first)) {
            return basename.substring(offset);
        }
        StringBuilder sb = new StringBuilder(end - offset);
        int i = offset;
        for (; i < end; i++) {
            char upper = basename.charAt(i);
            char lower = Character.toLowerCase(upper);
            if (upper == lower) {
                break;
            }
            sb.append(lower);
        }
        return sb.append(basename, i, end).toString();
    }
}
