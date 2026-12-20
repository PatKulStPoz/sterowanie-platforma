package platformaserver.user;

public class User {
    private final String login;
    private final String password;

    public User(String login, String password) {
        this.login = login;
        this.password = password;
    }

    public String login() {
        return login;
    }

    public boolean checkPassword(String password) {
        // Todo: Powinno być hashowane
        return this.password.equals(password);
    }
}
