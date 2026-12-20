package com.airtribe.library.cli;

import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.model.Branch;
import com.airtribe.library.service.BranchService;
import com.airtribe.library.util.LibraryClock;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The librarian's session: which branch they work at (checkouts and returns happen there) and
 * the library date. Until a branch is chosen, the first branch is used.
 */
public final class LibrarySession {

    private final BranchService branches;
    private final LibraryClock clock;
    private String branchId;

    public LibrarySession(BranchService branches, LibraryClock clock) {
        this.branches = Objects.requireNonNull(branches);
        this.clock = Objects.requireNonNull(clock);
    }

    public Branch workingBranch() {
        return workingBranchIfAny().orElseThrow(() -> new InvalidOperationException(
                "There is no branch yet. Add one under 'Inventory and branches' first."));
    }

    public Optional<Branch> workingBranchIfAny() {
        if (branchId != null) {
            Optional<Branch> chosen = branches.find(branchId);
            if (chosen.isPresent()) {
                return chosen;
            }
        }
        List<Branch> all = branches.list();
        if (all.isEmpty()) {
            return Optional.empty();
        }
        branchId = all.get(0).getId();
        return Optional.of(all.get(0));
    }

    public void switchTo(Branch branch) {
        branchId = Objects.requireNonNull(branch).getId();
    }

    public LocalDate today() {
        return clock.today();
    }

    public String workingBranchLabel() {
        return workingBranchIfAny().map(Branch::toString).orElse("none yet");
    }
}
