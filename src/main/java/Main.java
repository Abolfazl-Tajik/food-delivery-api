import HTTPhandler.*;
import com.sun.net.httpserver.HttpServer;
import entity.Role;
import entity.User;
import org.hibernate.Session;
import org.hibernate.Transaction;
import util.HibernateUtil;

import java.io.IOException;
import java.net.InetSocketAddress;
public class Main {
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = start(port);
        System.out.println("Listening on http://127.0.0.1:" + server.getAddress().getPort());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(0);
            HibernateUtil.shutdown();
        }));
        new java.util.concurrent.CountDownLatch(1).await();
    }

    static HttpServer start(int port) throws IOException {
        HibernateUtil.getSessionFactory();
        String phone = System.getenv("ADMIN_PHONE");
        String password = System.getenv("ADMIN_PASSWORD");
        if (phone != null && !phone.isBlank() && password != null && !password.isBlank()) {
            seedAdmin(phone, password);
        }
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/health", ex -> util.JsonHelper.sendJson(ex, 200, java.util.Map.of("status", "ok")));
        server.createContext("/auth", new UserHandler());
        server.createContext("/restaurants",      new RestaurantDispatcher());
        server.createContext("/orders",           new BuyerHandler());
        server.createContext("/transactions",     new OrderHandler());
        server.createContext("/payment/online",   new OrderHandler());
        server.createContext("/wallet/top-up",   new OrderHandler());
        server.createContext("/admin",          new AdminHandler());
        server.createContext("/favorites",     new BuyerHandler());
        server.createContext("/vendors",     new BuyerHandler());
        server.createContext("/item",     new BuyerHandler());
        server.createContext("/ratings",     new BuyerHandler());
        server.createContext("/coupons",     new BuyerHandler());
        server.createContext("/deliveries", new CourierHandler());

        server.start();
        return server;
    }

    private static void seedAdmin(String phone, String password) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Transaction tx = session.beginTransaction();
            Long count = session.createQuery(
                            "select count(u) from User u where u.role = :adminRole", Long.class)
                    .setParameter("adminRole", Role.ADMIN)
                    .uniqueResult();
            if (count == 0) {
                User admin = new User();
                admin.setFull_name("Local Admin");
                admin.setPhone(phone);
                
                admin.setPassword(util.PasswordUtil.hash(password));
                admin.setRole(Role.ADMIN);
                admin.setAddress("Local");
                session.persist(admin);
            }
            tx.commit();
        }

    }
}
