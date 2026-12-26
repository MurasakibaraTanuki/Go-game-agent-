package org.gomasters.mobile;

final class BoardAppearance {
    static final String SURFACE_KEY="boardSurface", STONES_KEY="boardStones", SIDES_KEY="coordinateSides";
    static final String PERSPECTIVE_KEY="boardPerspective";

    enum Surface {
        KAYA("Кая",0xffefc085,0xffc48d51,0xff52391f,0xff332418,true),
        WALNUT("Орех",0xffae805c,0xff815637,0xff352017,0xffffebc9,true),
        PAPER("Светлая",0xfff3ead7,0xffded1b5,0xff655b49,0xff322b22,false),
        GRAPHITE("Графит",0xff58616a,0xff424952,0xffaab5bf,0xfff2f5fa,false);

        final String label;
        final int light,dark,grid,coordinates;
        final boolean grain;
        Surface(String label,int light,int dark,int grid,int coordinates,boolean grain) {
            this.label=label;this.light=light;this.dark=dark;this.grid=grid;this.coordinates=coordinates;this.grain=grain;
        }
    }

    enum Stones {
        MATTE("Матовые"), GLOSS("Глянцевые"), SHELL("Сланец и ракушка");
        final String label;
        Stones(String label) {this.label=label;}
    }

    private BoardAppearance() {}
}
