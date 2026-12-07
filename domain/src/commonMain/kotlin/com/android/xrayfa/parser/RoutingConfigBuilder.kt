package com.android.xrayfa.parser

import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.Rule
import com.android.xrayfa.common.routing.defaultRouteList
import com.android.xrayfa.model.RoutingObject
import com.android.xrayfa.model.RuleObject

fun configuredRoutingRules(rules: List<Rule> = defaultRouteList): List<RuleObject> =
    (if (rules.any { it.outboundTag == null && it.balancerTag == null }) defaultRouteList else rules)
        .toRuleObjects()

fun buildRoutingConfig(
    domainStrategy: Int,
    rules: List<RuleObject>,
    priorityRules: List<RuleObject> = emptyList(),
): RoutingObject = RoutingObject(
    domainStrategy = when (domainStrategy) {
        DomainStrategy.ASIS.code -> "AsIs"
        DomainStrategy.IP_IF_NON_MATCH.code -> "IPIfNonMatch"
        DomainStrategy.IP_ON_DEMAND.code -> "IPOnDemand"
        else -> throw IllegalArgumentException("wrong domain strategy")
    },
    rules = priorityRules + rules,
)
