package ua.com.merchik.merchik.Activities.navigationMenu;

import java.util.List;

import ua.com.merchik.merchik.data.RealmModels.MenuItemFromWebDB;

public class MenuHeader {
    public final MenuItemFromWebDB menuItemFromWebDB;
    public final List<MenuItemFromWebDB> items;

    public MenuHeader(MenuItemFromWebDB menuItemFromWebDB, List<MenuItemFromWebDB> items) {
        this.menuItemFromWebDB = menuItemFromWebDB;
        this.items = items;
    }
}
