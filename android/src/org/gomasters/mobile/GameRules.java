package org.gomasters.mobile;

/** How the points are counted. Moves are the same in both: simple ko, no suicide. */
enum GameRules {
    JAPANESE("Японские","японские правила","japanese","Japanese",6.5,"Очки дают пустые пункты и пленные. Ход в своей территории стоит очко."),
    CHINESE("Китайские","китайские правила","chinese","Chinese",7.5,"Очки дают и камни, и пустые пункты. Ход в своей территории ничего не стоит.");

    final String title,label,engine,sgf,hint;
    /** The usual compensation for White. */
    final double komi;

    GameRules(String title,String label,String engine,String sgf,double komi,String hint) {
        this.title=title;this.label=label;this.engine=engine;this.sgf=sgf;this.komi=komi;this.hint=hint;
    }

    /** Games saved before the choice existed were played by the Chinese rules. */
    static GameRules find(String name) {
        for(GameRules rules:values())if(rules.name().equals(name))return rules;
        return CHINESE;
    }
}
