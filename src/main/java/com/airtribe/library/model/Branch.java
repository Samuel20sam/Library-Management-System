package com.airtribe.library.model;

import java.util.Objects;

/** A library branch. Copies, loans, returns, reservations and transfers all name a branch. */
public final class Branch implements Identifiable {

    public static final int MAX_NAME_LENGTH = 80;
    public static final int MAX_ADDRESS_LENGTH = 200;

    private final String id;
    private final String name;
    private final String address;

    public Branch(String id, String name, String address) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.address = Objects.requireNonNull(address, "address");
    }

    @Override
    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Branch branch && id.equals(branch.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id + " " + name;
    }
}
