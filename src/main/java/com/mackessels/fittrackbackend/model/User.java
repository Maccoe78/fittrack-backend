package com.mackessels.fittrackbackend.model;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.TRAINEE;

    @OneToMany(mappedBy = "user", cascade = CascadeType.REMOVE)
    private List<DietPlan> dietPlans = new ArrayList<>();

    @OneToMany(mappedBy = "user", cascade = CascadeType.REMOVE)
    private List<FoodEntry> foodEntries = new ArrayList<>();

    @ManyToOne
    @JoinColumn(name = "coach_id")
    private User coach;

    public User(){

    }

    public User(Long id, String name, String password){
        this.id = id;
        this.name = name;
        this.password = password;
    }

    public User(Long id, String name, String password, Role role) {
        this(id, name, password);
        this.role = role;
    }

    public Long getId(){
        return id;
    }

    public String getName(){
        return name;
    }

    public String getPassword(){
        return password;
    }

    public Role getRole(){return role;}

    public User getCoach(){return coach;}



    public void setId(Long id){this.id = id;}

    public void setName(String name){
        this.name = name;
    }

    public void setPassword(String password){
        this.password = password;
    }

    public void setRole(Role role){this.role = role;}

    public void setCoach(User coach){this.coach = coach;}



}

