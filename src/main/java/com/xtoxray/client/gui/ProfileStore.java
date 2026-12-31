package com.xtoxray.client.gui;

import java.util.List;

/** The profiles of one tool, for {@link ProfileScreen}. */
interface ProfileStore {
    String active();

    /** All profiles including the active one, sorted. */
    List<String> names();

    void select(String name);

    /** Makes a new profile, either with the default (or no) content or as a copy of the active one, and selects it. */
    void create(String name, boolean copy);

    /** Renames the active profile. */
    void rename(String name);

    /** Deletes the active profile and selects another one. */
    void delete();
}
