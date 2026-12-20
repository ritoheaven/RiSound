package com.risound.extension.network.login;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LoginWebPolicyTest {
    @Test
    public void aDomainMatchesOnlyItselfAndWholeLabelSubdomains() {
        assertTrue(LoginWebPolicy.isAllowed("https://vk.ru/", LoginWebPolicy.VK_DOMAINS));
        assertTrue(LoginWebPolicy.isAllowed("https://m.vk.ru/login", LoginWebPolicy.VK_DOMAINS));
        assertTrue(LoginWebPolicy.isAllowed("https://login.vk.com/?act=web_token", LoginWebPolicy.VK_DOMAINS));
        assertTrue(LoginWebPolicy.isAllowed("HTTPS://LOGIN.VK.RU/", LoginWebPolicy.VK_DOMAINS));
        assertTrue(LoginWebPolicy.isAllowed("https://vk.ru./login", LoginWebPolicy.VK_DOMAINS));
        // The domain argument is matched case-insensitively too.
        assertTrue(LoginWebPolicy.isAllowed("https://vk.ru/", "VK.RU"));

        assertFalse(LoginWebPolicy.isAllowed("https://evilvk.ru/", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://vkk.ru/", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://vk.ru.evil.com/", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://evil.com/?next=https://vk.ru/", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://vk.ru@evil.com/", LoginWebPolicy.VK_DOMAINS));
    }

    @Test
    public void youtubeAllowsGoogleAndYoutubeButNotLookalikes() {
        assertTrue(LoginWebPolicy.isAllowed("https://accounts.google.com/ServiceLogin",
                LoginWebPolicy.YOUTUBE_DOMAINS));
        assertTrue(LoginWebPolicy.isAllowed("https://music.youtube.com/", LoginWebPolicy.YOUTUBE_DOMAINS));
        assertTrue(LoginWebPolicy.isAllowed("https://consent.youtube.com/", LoginWebPolicy.YOUTUBE_DOMAINS));

        assertFalse(LoginWebPolicy.isAllowed("https://evilyoutube.com/", LoginWebPolicy.YOUTUBE_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://youtube.com.evil.com/", LoginWebPolicy.YOUTUBE_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://fakegoogle.com/", LoginWebPolicy.YOUTUBE_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://google.com.evil.com/", LoginWebPolicy.YOUTUBE_DOMAINS));
    }

    @Test
    public void onlyHttpsIsAllowed() {
        assertFalse(LoginWebPolicy.isAllowed("http://vk.ru/", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("ftp://vk.ru/", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("javascript:alert(1)", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("vk.ru/login", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("//vk.ru/login", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("file:///sdcard/login.html", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("content://com.example/login", LoginWebPolicy.VK_DOMAINS));
    }

    @Test
    public void malformedAddressesAreRejected() {
        assertFalse(LoginWebPolicy.isAllowed(null, LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https:///login", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://vk..ru/", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://.vk.ru/", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://v_k.ru/", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://v k.ru/", LoginWebPolicy.VK_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://[::1]/", LoginWebPolicy.VK_DOMAINS));
    }

    @Test
    public void yandexCallbackIsOnlyTheHttpsMusicHost() {
        assertTrue(LoginWebPolicy.isYandexCallback(
                "https://music.yandex.ru/#access_token=token&expires_in=1"));
        assertTrue(LoginWebPolicy.isYandexCallback("HTTPS://MUSIC.YANDEX.RU/#error=access_denied"));

        assertFalse(LoginWebPolicy.isYandexCallback("http://music.yandex.ru/#access_token=token"));
        assertFalse(LoginWebPolicy.isYandexCallback("https://music.yandex.com/#access_token=token"));
        assertFalse(LoginWebPolicy.isYandexCallback("https://oauth.yandex.ru/#access_token=token"));
        assertFalse(LoginWebPolicy.isYandexCallback("https://sub.music.yandex.ru/#access_token=token"));
        assertFalse(LoginWebPolicy.isYandexCallback(
                "https://music.yandex.ru.evil.com/#access_token=token"));
        assertFalse(LoginWebPolicy.isYandexCallback("https://evil.com/#access_token=token"));
        assertFalse(LoginWebPolicy.isYandexCallback(
                "https://music.yandex.ru@evil.com/#access_token=token"));
        assertFalse(LoginWebPolicy.isYandexCallback(null));
    }

    @Test
    public void yandexNavigationAllowsOnlyYandexDomains() {
        assertTrue(LoginWebPolicy.isAllowed("https://oauth.yandex.ru/authorize",
                LoginWebPolicy.YANDEX_DOMAINS));
        assertTrue(LoginWebPolicy.isAllowed("https://passport.yandex.com/", LoginWebPolicy.YANDEX_DOMAINS));
        assertTrue(LoginWebPolicy.isAllowed("https://music.yandex.ru/", LoginWebPolicy.YANDEX_DOMAINS));

        assertFalse(LoginWebPolicy.isAllowed("https://evilyandex.ru/", LoginWebPolicy.YANDEX_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://yandex.ru.evil.com/", LoginWebPolicy.YANDEX_DOMAINS));
        assertFalse(LoginWebPolicy.isAllowed("https://yandex.net/", LoginWebPolicy.YANDEX_DOMAINS));
    }
}
