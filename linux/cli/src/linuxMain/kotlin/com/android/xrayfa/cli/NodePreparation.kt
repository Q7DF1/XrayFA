package com.android.xrayfa.cli

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/**
 * Reject untrusted stored values before any process/network work, without logging parser errors.
 */
internal fun prepareStoredNode(
    record: JsonObject,
    parser: NodeParser,
    log: LogSession,
): ValidatedNode {
    val link = record.getValue("url").jsonPrimitive.content
    val outbound =
        try {
            parser.outbound(link)
        } catch (_: Exception) {
            fail(ExitCode.CONFIGURATION, "Stored node/link validation failed")
        }
    log.secrets = secretValues(outbound) + link
    if (record["protocol"] == JsonPrimitive("json-config")) log.secrets += secretValues(inspectCliJson(link))
    return try {
        ValidatedNode.from(record, outbound)
    } catch (_: Exception) {
        fail(ExitCode.CONFIGURATION, "Stored protocol or endpoint does not match parsed outbound")
    }
}
