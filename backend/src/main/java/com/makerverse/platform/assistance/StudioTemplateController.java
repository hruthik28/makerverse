package com.makerverse.platform.assistance;

import com.makerverse.identity.OwnerPrincipal;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

/** Authenticated, read-only template assistance. No endpoint applies a suggestion. */
@RestController
public final class StudioTemplateController {
    @GetMapping("/api/v1/studio-templates/{studio}")
    public ResponseEntity<List<StudioTemplateCatalogue.Template>> browse(
            @PathVariable StudioTemplateCatalogue.Studio studio) {
        requireOwner();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(StudioTemplateCatalogue.browse(studio));
    }

    @GetMapping("/api/v1/studio-templates/{studio}/suggestions")
    public ResponseEntity<StudioTemplateCatalogue.Suggestion> suggest(
            @PathVariable StudioTemplateCatalogue.Studio studio, @RequestParam String query) {
        requireOwner();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(StudioTemplateCatalogue.suggest(studio, query));
    }

    private static void requireOwner() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal))
            throw new IllegalStateException("Authenticated owner required");
    }
}
