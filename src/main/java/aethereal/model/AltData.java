package aethereal.model;

public final class AltData {
    public String username;
    public String password;

    public AltData() {
    }

    public AltData(String username, String password) {
        this.username = username;
        this.password = password != null ? password : "";
    }

    public String getUsername() {
        return this.username;
    }

    public String getPassword() {
        return this.password;
    }
}
