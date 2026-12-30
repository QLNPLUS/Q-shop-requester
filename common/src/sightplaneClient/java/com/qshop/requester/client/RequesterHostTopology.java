package com.qshop.requester.client;

/** The only addon-specific storage-role mapping handed to the actual host.
 * 9x3 visual footprint; no Slot object is created, removed, or renumbered. */
final class RequesterHostTopology {
    private RequesterHostTopology(){}
    static int[] small(){
        int[] receipt=new int[67];receipt[0]=1;receipt[1]=9;receipt[2]=3;receipt[3]=24;
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)
            receipt[4+row*9+col]=col<4?row*4+col:col==4?-1:12+row*4+col-5;
        for(int n=0;n<36;n++)receipt[31+n]=24+n;
        return receipt;
    }
}
