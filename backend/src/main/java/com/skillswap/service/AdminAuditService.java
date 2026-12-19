package com.skillswap.service;
import com.skillswap.entity.AdminAuditLog;
import com.skillswap.repository.AdminAuditRepository;
import java.time.*;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class AdminAuditService {
    private final AdminAuditRepository logs; private final Clock clock;
    private static final Pattern SECRET=Pattern.compile("(?i)(bearer\\s+\\S+|eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+|[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}|(?:password|token|secret)\\s*[:=]\\s*\\S+)");
    public AdminAuditService(AdminAuditRepository logs,Clock clock){this.logs=logs;this.clock=clock;}
    public static String safe(String text) {
        if(text==null)return null;
        return SECRET.matcher(text.replaceAll("[\\p{Cntrl}]", " ").strip()).replaceAll("[redacted]");
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void record(long actor,String action,String target,long id,String reason,String summary){
        String trace=MDC.get("traceId");
        if(trace!=null && !trace.matches("[A-Za-z0-9_-]{1,64}"))trace=null;
        logs.save(new AdminAuditLog(actor,action,target,id,LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC),
            safe(reason),safe(summary),"".equals(trace)?null:trace));
    }
}

