package org.delcom.ifs25023springbootcashflow.framework.auth;

import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.WrappedSession;
import jakarta.servlet.http.HttpSession;
import org.delcom.ifs25023springbootcashflow.domain.entity.User;
import org.delcom.ifs25023springbootcashflow.domain.repository.IUserRepository;

import java.util.Optional;

/**
 * Menyimpan sesi login di VaadinSession dan HTTP session sehingga tetap ada setelah refresh browser.
 * Tidak memakai cookie buatan sendiri: identitas hanya hidup selama HTTP session server.
 */
public final class AuthSession {
    private static final String USER_KEY = "currentUser";
    private static final String USER_ID_KEY = "currentUserId";
    private static final String LOGGED_OUT_KEY = "authLoggedOut";

    private AuthSession() {
    }

    public static void login(User user) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return;
        }
        session.setAttribute(LOGGED_OUT_KEY, Boolean.FALSE);
        session.setAttribute(USER_KEY, user);
        session.setAttribute(USER_ID_KEY, user.getId());

        WrappedSession httpSession = session.getSession();
        if (httpSession != null) {
            httpSession.setAttribute(USER_ID_KEY, user.getId());
            httpSession.setAttribute(LOGGED_OUT_KEY, Boolean.FALSE);
        }
    }

    /** Dipakai halaman login ringan (LightLoginFilter): menandai HTTP session sebagai sudah login. */
    static void markLoggedIn(HttpSession httpSession, int userId) {
        httpSession.setAttribute(LOGGED_OUT_KEY, Boolean.FALSE);
        httpSession.setAttribute(USER_ID_KEY, userId);
    }

    public static void logout() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return;
        }
        session.setAttribute(USER_KEY, null);
        session.setAttribute(USER_ID_KEY, null);
        session.setAttribute(LOGGED_OUT_KEY, Boolean.TRUE);
        WrappedSession httpSession = session.getSession();
        if (httpSession != null) {
            httpSession.setAttribute(USER_ID_KEY, null);
            httpSession.setAttribute(LOGGED_OUT_KEY, Boolean.TRUE);
        }
    }

    public static Optional<User> currentUser() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null || isLoggedOut(session)) {
            return Optional.empty();
        }
        Object value = session.getAttribute(USER_KEY);
        if (value instanceof User user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    /**
     * Mengambil user login; jika hilang karena refresh, pulihkan dari HTTP session + database.
     */
    public static Optional<User> currentUser(IUserRepository userRepository) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null && isLoggedOut(session)) {
            return Optional.empty();
        }
        Optional<User> existing = currentUser();
        if (existing.isPresent()) {
            return existing;
        }
        return restore(userRepository);
    }

    public static void refresh(User user) {
        login(user);
    }

    private static boolean isLoggedOut(VaadinSession session) {
        Object flag = session.getAttribute(LOGGED_OUT_KEY);
        if (Boolean.TRUE.equals(flag)) {
            return true;
        }
        WrappedSession httpSession = session.getSession();
        if (httpSession != null) {
            return Boolean.TRUE.equals(httpSession.getAttribute(LOGGED_OUT_KEY));
        }
        return false;
    }

    private static Optional<User> restore(IUserRepository userRepository) {
        Integer userId = readStoredUserId();
        if (userId == null) {
            return Optional.empty();
        }
        Optional<User> found = userRepository.findById(userId);
        found.ifPresent(AuthSession::login);
        return found;
    }

    private static Integer readStoredUserId() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null || isLoggedOut(session)) {
            return null;
        }
        Object fromVaadin = session.getAttribute(USER_ID_KEY);
        if (fromVaadin instanceof Integer id) {
            return id;
        }
        WrappedSession httpSession = session.getSession();
        if (httpSession != null) {
            Object fromHttp = httpSession.getAttribute(USER_ID_KEY);
            if (fromHttp instanceof Integer id) {
                return id;
            }
        }
        return null;
    }
}