package com.skillswap.service;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.matching.*;
import com.skillswap.repository.*;
import com.skillswap.exception.AuthException;
import com.skillswap.util.CoordinationText;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SkillMatchingService {
    private static final int BATCH=2048;
    private final UserRepository users;
    private final UserSkillRepository skills;
    private final AvailabilityRepository availability;
    private final ReviewRepository reviews;
    private final LearningSessionRepository sessions;
    private final SkillCompatibilityCalculator compatibility;
    private final ProficiencyCompatibilityCalculator proficiency;
    private final AvailabilityCompatibilityCalculator overlap;
    private final ReliabilityScoreCalculator reliability;
    private final MatchScoreCalculator scores;
    private final MatchMetrics metrics;
    private final Clock clock;
    private final SafetyService safety;

    public SkillMatchingService(UserRepository users,UserSkillRepository skills,AvailabilityRepository availability,
            ReviewRepository reviews,LearningSessionRepository sessions,SkillCompatibilityCalculator compatibility,
            ProficiencyCompatibilityCalculator proficiency,AvailabilityCompatibilityCalculator overlap,
            ReliabilityScoreCalculator reliability,MatchScoreCalculator scores,MatchMetrics metrics,Clock clock,SafetyService safety) {
        this.users=users; this.skills=skills; this.availability=availability; this.reviews=reviews; this.sessions=sessions;
        this.compatibility=compatibility; this.proficiency=proficiency; this.overlap=overlap; this.reliability=reliability;
        this.scores=scores; this.metrics=metrics; this.clock=clock; this.safety=safety;
    }
    private record Data(Map<Long,MatchUser> users,Map<Long,List<SkillFact>> skills,
                        Map<Long,List<WeeklyInterval>> availability,Map<Long,Double> ratings,
                        Map<Long,Long> reviewCounts,Map<Long,Long> completed) {}
    private record Context(MatchUser user,List<SkillFact> skills,List<WeeklyInterval> availability,Instant now,Set<Long> excluded) {}
    private record Ranked(MatchUser user,List<SkillFact> skills,SkillCompatibilityCalculator.Result match,
                          CommonAvailabilityDTO availability,MatchScoreBreakdownDTO breakdown,BigDecimal score,
                          Double rating,long reviews,long completed,int relevant) {
        long id(){return user.id();}
    }
    private static final Comparator<Ranked> BEST=Comparator
        .comparingInt((Ranked r)->r.match().type()==MatchType.MUTUAL_MATCH?0:1)
        .thenComparing(Ranked::score,Comparator.reverseOrder())
        .thenComparing(Comparator.comparingInt(Ranked::relevant).reversed())
        .thenComparing(Ranked::rating,Comparator.nullsLast(Comparator.reverseOrder()))
        .thenComparingLong(Ranked::id);

    private record SkillResult(SkillCompatibilityCalculator.Result match,double proficiency) {}
    private record AvailabilityKey(String zone,List<WeeklyInterval> intervals) {}
    /** Request-local bounded caches. The current user and evaluation instant are fixed for this request. */
    private static final class EvaluationCache {
        final Map<List<SkillFact>,SkillResult> skills=bounded();
        final Map<AvailabilityKey,AvailabilityCompatibilityCalculator.Result> availability=bounded();
        private static <K,V> Map<K,V> bounded() {
            return new LinkedHashMap<>(64,.75f,true) {
                @Override protected boolean removeEldestEntry(Map.Entry<K,V> eldest){return size()>512;}
            };
        }
    }

    private Data load(Collection<Long> ids,boolean stats) {
        Map<Long,MatchUser> people=new HashMap<>();
        Map<Long,List<SkillFact>> facts=new HashMap<>();
        Map<Long,List<WeeklyInterval>> times=new HashMap<>();
        Map<Long,Double> ratings=new HashMap<>();
        Map<Long,Long> counts=new HashMap<>(), completed=new HashMap<>();
        if(ids.isEmpty()) return new Data(people,facts,times,ratings,counts,completed);
        for(var u:users.matchUsers(ids)) people.put(u.id(),u);
        for(var row:skills.matchSkillsForUsers(ids))
            facts.computeIfAbsent(row.userId(),k->new ArrayList<>()).add(row.fact());
        for(var a:availability.intervalsForUsers(ids))
            times.computeIfAbsent(a.userId(),k->new ArrayList<>()).add(a.interval());
        if(stats) {
            for(var row:reviews.stats(ids)) {
                Long id=(Long)row[0]; ratings.put(id,((Number)row[1]).doubleValue()); counts.put(id,((Number)row[2]).longValue());
            }
            for(var row:sessions.completedStats(ids)) {
                long n=((Number)row[2]).longValue();
                completed.merge((Long)row[0],n,Long::sum); completed.merge((Long)row[1],n,Long::sum);
            }
        }
        return new Data(people,facts,times,ratings,counts,completed);
    }
    private Context context(long me) {
        Data d=load(List.of(me),false);
        MatchUser u=d.users().get(me);
        if(u==null) throw new AuthException();
        return new Context(u,d.skills().getOrDefault(me,List.of()),d.availability().getOrDefault(me,List.of()),clock.instant(),safety.excluded(me));
    }
    private List<MatchedSkillDTO> views(Collection<SkillFact> facts) {
        return facts.stream().sorted(Comparator.comparing(SkillFact::id)).map(s->
            new MatchedSkillDTO(s.id(),s.name(),s.categoryId(),s.type(),s.current(),s.desired())).toList();
    }
    private String names(List<SkillFact> facts) {
        String result=String.join(", ",facts.stream().limit(3).map(SkillFact::name).toList());
        return facts.size()>3?result+" and "+(facts.size()-3)+" more":result;
    }
    private String explanation(SkillCompatibilityCalculator.Result match,CommonAvailabilityDTO common) {
        List<String> parts=new ArrayList<>();
        if(!match.matchedTeaching().isEmpty()) parts.add("You can learn "+names(match.matchedTeaching())+" from this user.");
        if(!match.matchedLearning().isEmpty()) parts.add("They want to learn "+names(match.matchedLearning())+" from you.");
        if(!common.known()) parts.add("Availability is unknown.");
        else if(common.overlapMinutes()>0) parts.add("You share "+common.overlapMinutes()+" minutes of availability in the evaluation window.");
        else parts.add("No overlapping availability was found in the evaluation window.");
        return String.join(" ",parts);
    }
    private Ranked evaluate(Context current,long id,Data d,EvaluationCache cache) {
        MatchUser candidate=d.users().get(id);
        if(candidate==null || id==current.user().id()) return null;
        if(current.excluded().contains(id)) return null;
        var theirSkills=d.skills().getOrDefault(id,List.of());
        var skillResult=cache.skills.computeIfAbsent(List.copyOf(theirSkills),key->new SkillResult(
            compatibility.calculate(current.skills(),key),proficiency.calculate(current.skills(),key)));
        var match=skillResult.match();
        if(match.type()==MatchType.NO_MATCH) return null;
        var availabilityKey=new AvailabilityKey(candidate.timezone(),List.copyOf(d.availability().getOrDefault(id,List.of())));
        var common=cache.availability.computeIfAbsent(availabilityKey,key->overlap.calculate(
            current.availability(),current.user().timezone(),key.intervals(),key.zone(),current.now()));
        double p=skillResult.proficiency();
        Double rating=d.ratings().get(id); long count=d.reviewCounts().getOrDefault(id,0L), completed=d.completed().getOrDefault(id,0L);
        double q=reliability.calculate(rating,count,completed);
        var breakdown=scores.breakdown(match.forward(),match.reverse(),common.score(),p,q);
        BigDecimal score=scores.calculate(breakdown);
        return new Ranked(candidate,theirSkills,match,common.summary(),breakdown,score,rating,count,completed,match.relevantCount());
    }
    private MatchRecommendationDTO view(Ranked r) {
        var candidate=r.user();var theirSkills=r.skills();var match=r.match();var common=r.availability();
        String publicName=ProfileAssembler.publicName(candidate.displayName(),candidate.username());
        return new MatchRecommendationDTO(candidate.id(),candidate.username(),publicName,CoordinationText.safeForDisplay(candidate.bio()),
            ProfileAssembler.initials(publicName),
            views(compatibility.index(theirSkills,SkillType.TEACH).values()),
            views(compatibility.index(theirSkills,SkillType.LEARN).values()),
            views(match.matchedTeaching()),views(match.matchedLearning()),match.type(),r.score(),scores.label(r.score()),r.breakdown(),
            common,r.rating(),r.reviews(),r.completed(),explanation(match,common));
    }
    private List<Long> ids(Context ctx,long after,Long category,Long skill,Collection<LearningMode> modes) {
        // A sentinel keeps IN lists valid on both H2 and MySQL when a direction is empty.
        Set<Long> learn=new HashSet<>(compatibility.index(ctx.skills(),SkillType.LEARN).keySet()); learn.add(-1L);
        Set<Long> teach=new HashSet<>(compatibility.index(ctx.skills(),SkillType.TEACH).keySet()); teach.add(-1L);
        return skills.candidateIds(ctx.user().id(),after,learn,teach,category,skill,modes,PageRequest.of(0,BATCH));
    }
    @Transactional(readOnly=true)
    public PageResponse<MatchRecommendationDTO> recommend(long me,int page,int size,BigDecimal minScore,
            MatchType type,Long category,Long skill,LearningMode mode) {
        if(page<0 || page>1000 || size<1 || size>100 || minScore!=null &&
            (minScore.signum()<0 || minScore.compareTo(BigDecimal.valueOf(100))>0))
            throw new IllegalArgumentException("Invalid recommendation pagination or score");
        long started=System.nanoTime();
        try {
            Context ctx=context(me);
            if(ctx.skills().isEmpty() || type==MatchType.NO_MATCH) return new PageResponse<>(List.of(),page,size,0,0);
            Collection<LearningMode> modes=mode==null?EnumSet.allOf(LearningMode.class):
                mode==LearningMode.BOTH?List.of(LearningMode.BOTH):List.of(mode,LearningMode.BOTH);
            int capacity=Math.multiplyExact(page+1,size);
            PriorityQueue<Ranked> top=new PriorityQueue<>(capacity,BEST.reversed());
            var cache=new EvaluationCache();
            long after=0,total=0;
            while(true) {
                long t=System.nanoTime();
                List<Long> batch=ids(ctx,after,category,skill,modes); metrics.selection(System.nanoTime()-t);
                if(batch.isEmpty()) break;
                after=batch.get(batch.size()-1);
                Data data=load(batch,true);
                t=System.nanoTime();
                for(Long id:batch) {
                    Ranked r=evaluate(ctx,id,data,cache);
                    if(r==null || type!=null && r.match().type()!=type ||
                        minScore!=null && r.score().compareTo(minScore)<0) continue;
                    total++;
                    if(top.size()<capacity) top.add(r);
                    else if(BEST.compare(r,top.peek())<0) { top.poll(); top.add(r); }
                }
                metrics.scoring(System.nanoTime()-t);
                if(batch.size()<BATCH) break;
            }
            List<Ranked> ranked=new ArrayList<>(top); ranked.sort(BEST);
            int from=Math.min(page*size,ranked.size()), to=Math.min(from+size,ranked.size());
            return new PageResponse<>(ranked.subList(from,to).stream().map(this::view).toList(),page,size,total,
                (int)Math.min(Integer.MAX_VALUE,(total+size-1)/size));
        } finally { metrics.request(System.nanoTime()-started); }
    }
    @Transactional(readOnly=true)
    public MatchRecommendationDTO detail(long me,long candidate) {
        Context ctx=context(me);
        if(me==candidate) throw new EntityNotFoundException();
        Data data=load(List.of(candidate),true);
        Ranked result=evaluate(ctx,candidate,data,new EvaluationCache());
        if(result==null) throw new EntityNotFoundException();
        return view(result);
    }
}


