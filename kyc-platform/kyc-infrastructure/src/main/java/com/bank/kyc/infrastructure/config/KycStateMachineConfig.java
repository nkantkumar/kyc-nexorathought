package com.bank.kyc.infrastructure.config;

import com.bank.kyc.domain.model.KycEvent;
import com.bank.kyc.domain.model.KycStatus;
import com.bank.kyc.domain.model.RiskScore;
import org.springframework.context.annotation.Configuration;
import org.springframework.statemachine.config.EnableStateMachineFactory;
import org.springframework.statemachine.config.EnumStateMachineConfigurerAdapter;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;
import org.springframework.statemachine.guard.Guard;

import java.math.BigDecimal;
import java.util.EnumSet;

@Configuration
@EnableStateMachineFactory
public class KycStateMachineConfig extends EnumStateMachineConfigurerAdapter<KycStatus, KycEvent> {

    @Override
    public void configure(StateMachineStateConfigurer<KycStatus, KycEvent> states) throws Exception {
        states.withStates()
            .initial(KycStatus.SUBMITTED)
            .states(EnumSet.allOf(KycStatus.class))
            .end(KycStatus.AUTO_APPROVED)
            .end(KycStatus.APPROVED)
            .end(KycStatus.REJECTED)
            .end(KycStatus.WITHDRAWN)
            .end(KycStatus.EXPIRED);
    }

    @Override
    public void configure(StateMachineTransitionConfigurer<KycStatus, KycEvent> transitions) throws Exception {
        transitions
            // Submitted to Documents Received
            .withExternal()
                .source(KycStatus.SUBMITTED).target(KycStatus.DOCUMENTS_RECEIVED)
                .event(KycEvent.DOCUMENTS_UPLOADED)
            .and()
            // Documents Received to Checks In Progress
            .withExternal()
                .source(KycStatus.DOCUMENTS_RECEIVED).target(KycStatus.CHECKS_IN_PROGRESS)
                .event(KycEvent.OCR_COMPLETE)
            .and()
            // Checks Complete -> Auto Approved (Low Risk)
            .withExternal()
                .source(KycStatus.CHECKS_IN_PROGRESS).target(KycStatus.AUTO_APPROVED)
                .event(KycEvent.CHECKS_COMPLETE)
                .guard(lowRiskGuard())
            .and()
            // Checks Complete -> Pending Review (Medium Risk)
            .withExternal()
                .source(KycStatus.CHECKS_IN_PROGRESS).target(KycStatus.PENDING_REVIEW)
                .event(KycEvent.CHECKS_COMPLETE)
                .guard(mediumRiskGuard())
            .and()
            // Checks Complete -> Rejected (Very High/Sanctions Hit)
            .withExternal()
                .source(KycStatus.CHECKS_IN_PROGRESS).target(KycStatus.REJECTED)
                .event(KycEvent.CHECKS_COMPLETE)
                .guard(highRiskGuard())
            .and()
            // Pending Review -> Approved
            .withExternal()
                .source(KycStatus.PENDING_REVIEW).target(KycStatus.APPROVED)
                .event(KycEvent.OFFICER_APPROVED)
            .and()
            // Pending Review -> Rejected
            .withExternal()
                .source(KycStatus.PENDING_REVIEW).target(KycStatus.REJECTED)
                .event(KycEvent.OFFICER_REJECTED)
            .and()
            // Pending Review -> Escalated
            .withExternal()
                .source(KycStatus.PENDING_REVIEW).target(KycStatus.ESCALATED)
                .event(KycEvent.OFFICER_ESCALATED)
            .and()
            // Escalated -> Approved
            .withExternal()
                .source(KycStatus.ESCALATED).target(KycStatus.APPROVED)
                .event(KycEvent.SENIOR_APPROVED)
            .and()
            // Escalated -> Rejected
            .withExternal()
                .source(KycStatus.ESCALATED).target(KycStatus.REJECTED)
                .event(KycEvent.SENIOR_REJECTED)
            .and()
            // SLA Expired from active states
            .withExternal()
                .source(KycStatus.SUBMITTED).target(KycStatus.EXPIRED)
                .event(KycEvent.SLA_EXPIRED)
            .and()
            .withExternal()
                .source(KycStatus.DOCUMENTS_RECEIVED).target(KycStatus.EXPIRED)
                .event(KycEvent.SLA_EXPIRED)
            .and()
            .withExternal()
                .source(KycStatus.CHECKS_IN_PROGRESS).target(KycStatus.EXPIRED)
                .event(KycEvent.SLA_EXPIRED)
            .and()
            .withExternal()
                .source(KycStatus.PENDING_REVIEW).target(KycStatus.EXPIRED)
                .event(KycEvent.SLA_EXPIRED)
            .and()
            .withExternal()
                .source(KycStatus.ESCALATED).target(KycStatus.EXPIRED)
                .event(KycEvent.SLA_EXPIRED);
    }

    private Guard<KycStatus, KycEvent> lowRiskGuard() {
        return context -> {
            RiskScore score = (RiskScore) context.getExtendedState().getVariables().get("riskScore");
            if (score == null) return false;
            return score.value().compareTo(new BigDecimal("25")) < 0 
                && !score.hasSanctionsHit() 
                && !score.hasPepHit();
        };
    }

    private Guard<KycStatus, KycEvent> mediumRiskGuard() {
        return context -> {
            RiskScore score = (RiskScore) context.getExtendedState().getVariables().get("riskScore");
            if (score == null) return true; // default fallback to human review
            return score.value().compareTo(new BigDecimal("25")) >= 0 
                && score.value().compareTo(new BigDecimal("75")) < 0
                && !score.hasSanctionsHit();
        };
    }

    private Guard<KycStatus, KycEvent> highRiskGuard() {
        return context -> {
            RiskScore score = (RiskScore) context.getExtendedState().getVariables().get("riskScore");
            if (score == null) return false;
            return score.value().compareTo(new BigDecimal("75")) >= 0 
                || score.hasSanctionsHit();
        };
    }
}
