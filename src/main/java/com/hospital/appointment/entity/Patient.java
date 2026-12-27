package com.hospital.appointment.entity;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.persistence.*;
import java.util.Locale;
import jakarta.validation.constraints.*;

@Entity
@Table(name = "patients")
public class Patient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Patient name is required")
    @Size(max = 255, message = "Name cannot exceed 255 characters")
    private String name;

    @NotBlank(message = "Email is required")
    @Email(message = "Please enter a valid email")
    @Size(max = 254, message = "Email cannot exceed 254 characters")
    @Column(unique = true)
    private String email;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[0-9]{10}$",
            message = "Phone number must contain 10 digits")
    private String phone;

    @NotNull(message = "Age is required")
    @Min(value = 1, message = "Age must be at least 1")
    @Max(value = 120, message = "Age cannot exceed 120")
    private Integer age;

    @NotBlank(message = "Gender is required")
    @Pattern(regexp = "Male|Female|Other", message = "Select Male, Female or Other")
    private String gender;

    // Default Constructor
    public Patient() {
    }

    // Getters and Setters

    public Long getId() {
        return id;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setName(String name) {
        this.name = name == null ? null : name.strip();
    }

    public String getEmail() {
        return email;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setEmail(String email) {
        this.email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    public String getPhone() {
        return phone;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setPhone(String phone) {
        this.phone = phone == null ? null : phone.strip();
    }

    public Integer getAge() {
        return age;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setAge(Integer age) {
        this.age = age;
    }

    public String getGender() {
        return gender;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setGender(String gender) {
        this.gender = gender == null ? null : gender.strip();
    }
}
