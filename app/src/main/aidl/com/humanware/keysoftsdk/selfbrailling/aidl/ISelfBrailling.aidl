package com.humanware.keysoftsdk.selfbrailling.aidl;

interface ISelfBrailling {
    int getBrailleDisplayDotsSizeX();
    int getBrailleDisplayDotsSizeY();
    void displayDots(in String dotsMatrix);
    void announceText(in String text);
    int[] getTouchCoordinates();
    int[] getPreciseTouchCoordinates();
}
