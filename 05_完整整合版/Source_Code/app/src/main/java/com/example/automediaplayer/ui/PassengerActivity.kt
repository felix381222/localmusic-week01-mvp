package com.example.automediaplayer.ui

/** 独立副驾Activity，复用主屏的MediaBrowser客户端，绝不创建第二个播放器。 */
class PassengerActivity : MainActivity() { override val passengerScreen = true }
