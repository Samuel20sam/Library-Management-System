package com.airtribe.library.cli;

import java.util.List;

/**
 * One entry of the main menu, with its own list of actions. {@link ConsoleMenu} shows any list
 * of sections, so a new section is a new class and the menu itself does not change (Open/Closed).
 */
public interface MenuSection {

    String title();

    List<MenuAction> actions();
}
