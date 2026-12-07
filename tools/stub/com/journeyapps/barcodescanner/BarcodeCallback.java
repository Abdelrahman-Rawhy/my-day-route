package com.journeyapps.barcodescanner;public interface BarcodeCallback{void barcodeResult(BarcodeResult r);default void possibleResultPoints(java.util.List<com.google.zxing.ResultPoint> p){}}
