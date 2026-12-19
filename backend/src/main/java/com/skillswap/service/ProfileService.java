package com.skillswap.service;
import com.skillswap.dto.*;
import com.skillswap.entity.*;
import com.skillswap.exception.*;
import com.skillswap.repository.*;
import java.util.*;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityNotFoundException;
import com.skillswap.util.CoordinationText;

@Service
public class ProfileService {
    private final UserRepository users;
    private final ProfileAssembler assembler;
    public ProfileService(UserRepository users,ProfileAssembler assembler) { this.users=users; this.assembler=assembler; }
    public static String language(String value) {
        try {
            String tag=new Locale.Builder().setLanguageTag(value.strip()).build().toLanguageTag();
            if(tag.equals("und") || tag.length()>35) throw new IllegalArgumentException();
            return tag;
        } catch(RuntimeException e) { throw new InvalidRequestException("Invalid language tag."); }
    }
    @Transactional(readOnly=true) public MyProfile mine(long id) {
        return assembler.mine(users.findWithRoleById(id).filter(User::isActive).orElseThrow(AuthException::new));
    }
    @Transactional public MyProfile update(long id,UserProfileRequest req) {
        if(CoordinationText.containsContactOrLocation(req.displayName()) || CoordinationText.containsContactOrLocation(req.bio()))
            throw new InvalidRequestException("Keep contact details, locations and links out of your public profile.");
        User u=users.lockById(id).filter(User::isActive).orElseThrow(AuthException::new);
        String username=req.username()==null?null:req.username().strip().toLowerCase(Locale.ROOT);
        if(username!=null) users.findByUsername(username).filter(other->!other.getId().equals(id)).ifPresent(other->{
            throw new ResourceConflictException("Username is already in use.");
        });
        Set<String> languages=null;
        if(req.languages()!=null) {
            languages=new TreeSet<>(); for(String value:req.languages()) languages.add(language(value));
        }
        u.updateProfile(req.displayName().strip(),req.bio()==null?null:req.bio().strip(),req.timezone());
        u.updatePreferences(username,languages,req.preferredLearningMode());
        users.flush();
        return assembler.mine(u);
    }
    @Transactional(readOnly=true) public PublicProfile publicProfile(long id) {
        if(!users.existsByIdAndActiveTrue(id)) throw new EntityNotFoundException();
        return assembler.publicProfiles(List.of(id)).get(id);
    }
}
