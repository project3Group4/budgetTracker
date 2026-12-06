import { useRouter } from "expo-router";
import { useEffect, useState } from "react";
import {
  Alert,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import * as SecureStore from "expo-secure-store";

const API_URL =
  process.env.EXPO_PUBLIC_API_URL ??
  (Platform.OS === "android"
    ? "http://10.0.2.2:8080"
    : "http://localhost:8080");


type User = {
  id: number;
  email: string;
  displayName: string;
  role: string;
};

type Category = {
  id: number;
  name: string;
  is_active: boolean;
  createdByUserId: number | null;
};

async function getToken(): Promise<string | null> {
  if (Platform.OS === "web") {
    return localStorage.getItem("app_jwt");
  }

  return SecureStore.getItemAsync("app_jwt");
}

export default function ProfilePage() {
  const [user, setUser] = useState<User | null>(null);
  const [displayName, setDisplayName] = useState("");
  const [savedDisplayName, setSavedDisplayName] = useState("");
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  const [categories, setCategories] = useState<Category[]>([]);
  const [categoryName, setCategoryName] = useState("");
  const [categoryMessage, setCategoryMessage] = useState("");
  const [categoryLoading, setCategoryLoading] = useState(false);
  const [creatingCategory, setCreatingCategory] = useState(false);
  const [deleteEmail, setDeleteEmail] = useState("");
  const [deletingUser, setDeletingUser] = useState(false);

  useEffect(() => {
    loadProfile();
  }, []);

  useEffect(() => {
  if (user?.role === "ADMIN") {
    loadCategories();
  }
}, [user]);

  async function loadProfile() {
    try {
      const token = await getToken();

      if (!token) {
        setMessage("You must be signed in.");
        return;
      }

      const response = await fetch(`${API_URL}/api/v1/user/me`, {
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });

      if (!response.ok) {
        setMessage("Unable to load your profile.");
        return;
      }

      const data: User = await response.json();

      setUser(data);
      setDisplayName(data.displayName);
      setSavedDisplayName(data.displayName);
    } catch {
      setMessage("Unable to connect to the server.");
    } finally {
      setLoading(false);
    }
  }

  async function saveDisplayName() {
    if (displayName.trim() === "") {
      setMessage("Display name cannot be blank.");
      return;
    }

    try {
      setSaving(true);
      setMessage("");

      const token = await getToken();

      if (!token) {
        setMessage("You must be signed in.");
        return;
      }

      const response = await fetch(`${API_URL}/api/v1/user/me`, {
        method: "PATCH",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          displayName: displayName.trim(),
        }),
      });

      if (!response.ok) {
        setMessage("Unable to update your display name.");
        return;
      }

      const updatedUser: User = await response.json();

      setUser(updatedUser);
      setDisplayName(updatedUser.displayName);
      setSavedDisplayName(updatedUser.displayName);

      // this makes sure the display name is updated when you go back to the homescreen
      if (Platform.OS === "web") {
          localStorage.setItem("app_user", JSON.stringify(updatedUser));
      } else {
          await SecureStore.setItemAsync("app_user", JSON.stringify(updatedUser));
      }

      setMessage("Display name updated successfully.");
    } catch {
      setMessage("Unable to connect to the server.");
    } finally {
      setSaving(false);
    }
  }

  function cancelDisplayNameEdit() {
    setDisplayName(savedDisplayName);
    setMessage("");
  }

  async function loadCategories() {
    try {
      setCategoryLoading(true);

      const token = await getToken();

      if (!token) {
        setCategoryMessage("You must be signed in.");
        return;
      }

      const response = await fetch(
        `${API_URL}/api/v1/categories?activeOnly=false&size=100`,
        {
          headers: {
            Authorization: `Bearer ${token}`,
          },
        }
      );

      if (!response.ok) {
        setCategoryMessage("Unable to load categories.");
        return;
      }

      const data = await response.json();
      setCategories(data.content);
    } catch {
      setCategoryMessage("Unable to connect to the server.");
    } finally {
      setCategoryLoading(false);
    }
  }

  async function createCategory(){
    if(categoryName.trim() === ""){
      setCategoryMessage("Category name cannot be blank.")
      return;
    }

    try{
      setCreatingCategory(true);
      setCategoryMessage("");

      const token = await getToken();

      if(!token){
        setCategoryMessage("You must be signed in.")
        return;
      }

      const response = await fetch(`${API_URL}/api/v1/categories`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          name: categoryName.trim(),
          is_active: true,
        }),
      });

      if(!response.ok){
        setCategoryMessage("Unable to create category.");
        return;
      }

      const newCategory: Category = await response.json();

      setCategories((previousCategories) => [
        ...previousCategories,
        newCategory,
      ]);

      setCategoryName("");
      setCategoryMessage("Category created successfully.")

    } catch{
      setCategoryMessage("Unable to connect to the server.");
    } finally {
      setCreatingCategory(false);
    }
  }

  async function updateCategoryStatus( categoryId: number, isActive: boolean){
      try{
      
      const token = await getToken();

      if(!token){
        setCategoryMessage("You must be signed in.");
        return;
      }

      const response = await fetch(
        `${API_URL}/api/v1/categories/${categoryId}`,
        {
          method: "PATCH",
          headers: {
            "Content-Type" : "application/json",
            Authorization: `Bearer ${token}`,
          },
          body: JSON.stringify({
            is_active: isActive,
          }),
        }
      );

      if(!response.ok){
        setCategoryMessage("Unable to update category.");
        return;
      }

      setCategories((previousCategories) =>
        previousCategories.map((category) =>
        category.id === categoryId ? {...category, is_active: isActive} : category
    )
      );

      setCategoryMessage(isActive ? "Category activated." : "Category deactivated.");
    } catch {
      setCategoryMessage("Unable to connect to the server.");
    }
  }

  async function findUserToDelete() {
      const email = deleteEmail.trim();

      if (email === "") {
        showPopup("Error", "Please enter an email address.");
        return;
      }

      try {
        setDeletingUser(true);

        const token = await getToken();

        if (!token) {
          showPopup("Error", "You must be signed in.");
          return;
        }

        const response = await fetch(
          `${API_URL}/api/v1/user?email=${encodeURIComponent(email)}`,
          {
            headers: {
              Authorization: `Bearer ${token}`,
            },
          }
        );

        if (response.status === 400) {
          showPopup("Error", "Please enter a valid email address.");
          return;
        }

        if (!response.ok) {
          showPopup("Error", "Unable to search for user.");
          return;
        }

        const data = await response.json();
        const targetUser: User | undefined = data.content[0];

        if (!targetUser) {
          showPopup("Error", "User not found.");
          return;
        }

        if (targetUser.role === "ADMIN" && targetUser.id !== user?.id) {
          showPopup("Error", "You cannot delete another administrator.");
          return;
        }

        confirmDeleteUser(targetUser);

      } catch {
        showPopup("Error", "Unable to connect to the server.");
      } finally {
        setDeletingUser(false);
      }
    }

  async function deleteUser(targetUser: User) {
    try {
      setDeletingUser(true);

      const token = await getToken();

      if (!token) {
        showPopup("Error", "You must be signed in.");
        return;
      }

      const response = await fetch(
        `${API_URL}/api/v1/user/${targetUser.id}`,
        {
          method: "DELETE",
          headers: {
            Authorization: `Bearer ${token}`,
          },
        }
      );

      if (response.status === 403) {
        showPopup("Error", "You cannot delete this user.");
        return;
      }

      if (response.status === 404) {
        showPopup("Error", "User not found.");
        return;
      }

      if (!response.ok) {
        showPopup("Error", "Unable to delete user.");
        return;
      }

      setDeleteEmail("");

      if (targetUser.id === user?.id) {
        await handleDeletedAccount();
      } else {
        showPopup("Success", "User deleted successfully.");
      }

    } catch {
      showPopup("Error", "Unable to connect to the server.");
    } finally {
      setDeletingUser(false);
    }
  }

  async function handleDeletedAccount() {
    if (Platform.OS === "web") {
      localStorage.removeItem("app_jwt");
      localStorage.removeItem("app_user");
    } else {
      await SecureStore.deleteItemAsync("app_jwt");
      await SecureStore.deleteItemAsync("app_user");
    }

    showPopup("Success", "User deleted successfully.");

    router.replace("/");
  }

  function showPopup(title: string, message: string) {
    if (Platform.OS === "web") {
      window.alert(message);
    } else {
      Alert.alert(title, message);
    }
  }

  function confirmDeleteUser(targetUser: User) {
    const message =
      `Are you sure you want to delete ${targetUser.email}? ` +
      "This action cannot be undone.";

    if (Platform.OS === "web") {
      if (window.confirm(message)) {
        void deleteUser(targetUser);
      }
    } else {
      Alert.alert("Confirm Deletion", message, [
        {
          text: "Cancel",
          style: "cancel",
        },
        {
          text: "Delete",
          style: "destructive",
          onPress: () => void deleteUser(targetUser),
        },
      ]);
    }
  }

  const router = useRouter();

  const goToHome = () => {
      router.push("/home");
  };

  if (loading) {
    return (
      <View style={styles.center}>
        <Text>Loading profile...</Text>
      </View>
    );
  }

  return (
    <ScrollView contentContainerStyle={styles.container}>
      <View style={styles.card}>
        <Text style={styles.title}>Profile</Text>

        <Text style={styles.label}>Display Name</Text>

        <TextInput
          style={styles.input}
          value={displayName}
          onChangeText={setDisplayName}
          placeholder="Enter your display name"
        />

        {message !== "" && <Text style={styles.message}>{message}</Text>}

        <View style={styles.buttonRow}>
          <Pressable
            style={[styles.button, styles.halfButton]}
            onPress={saveDisplayName}
            disabled={saving}
          >
            <Text style={styles.buttonText}>
              {saving ? "Saving..." : "Save Changes"}
            </Text>
          </Pressable>

          <Pressable
            style={[styles.cancelButton, styles.halfButton]}
            onPress={cancelDisplayNameEdit}
            disabled={saving}
          >
            <Text style={styles.cancelButtonText}>
              Cancel
            </Text>
          </Pressable>
        </View>

        {user && (
          <>
            <Text style={styles.info}>Email: {user.email}</Text>
            <Text style={styles.info}>Role: {user.role}</Text>
          </>
        )}

        {user?.role === "ADMIN" && (
          <View style={styles.adminSection}>
            <Text style={styles.sectionTitle}>Category Management</Text>

            <TextInput
              style={styles.input}
              value={categoryName}
              onChangeText={setCategoryName}
              placeholder="New category name"
            />

            <Pressable
              style={styles.button}
              onPress={createCategory}
              disabled={creatingCategory}
            >
              <Text style={styles.buttonText}>
                {creatingCategory ? "Creating..." : "Create Category"}
              </Text>
            </Pressable>

            {categoryLoading ? (
              <Text style={styles.info}>Loading categories...</Text>
            ) : (
              categories.map((category) => (
                <View key={category.id} style={styles.categoryRow}>
                  <View>
                    <Text style={styles.categoryName}>{category.name}</Text>
                    <Text style={styles.categoryStatus}>
                      {category.is_active ? "Active" : "Inactive"}
                    </Text>
                  </View>

                  
                <Pressable style={category.is_active ? styles.deactivateButton : styles.activateButton}
                  onPress={() =>
                    updateCategoryStatus(
                      category.id,
                      !category.is_active
                    )
                  }
                >
                  <Text style={styles.deactivateButtonText}>
                    {category.is_active ? "Deactivate" : "Activate"}
                  </Text>
                </Pressable>
                  
                </View>
              ))
            )}

            {categoryMessage !== "" && (
              <Text style={styles.message}>{categoryMessage}</Text>
            )}
          </View>
        )}

        {user?.role === "ADMIN" && (
          <View style={styles.adminSection}>
            <Text style={styles.sectionTitle}>User Management</Text>

            <TextInput
              style={styles.input}
              value={deleteEmail}
              onChangeText={setDeleteEmail}
              placeholder="Enter user's email"
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              editable={!deletingUser}
            />

            <Pressable
              style={styles.deleteUserButton}
              onPress={findUserToDelete}
              disabled={deletingUser}
            >
              <Text style={styles.buttonText}>
                {deletingUser ? "Processing..." : "Delete User"}
              </Text>
            </Pressable>
          </View>
        )}

        <Pressable 
          style={styles.button}
          onPress={goToHome}
          disabled={saving}>
          <Text style={styles.buttonText}>
            Home
          </Text>
        </Pressable>
      </View>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: {
    flexGrow: 1,
    padding: 24,
    justifyContent: "center",
    backgroundColor: "#F1F5F9",
  },
  center: {
    flex: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  card: {
    width: "100%",
    maxWidth: 550,
    alignSelf: "center",
    padding: 24,
    borderRadius: 20,
    backgroundColor: "#FFFFFF",
  },
  title: {
    fontSize: 30,
    fontWeight: "bold",
    color: "#172E29",
    marginBottom: 24,
  },
  label: {
    fontSize: 16,
    fontWeight: "600",
    marginBottom: 8,
  },
  input: {
    borderWidth: 1,
    borderColor: "#CBD5E1",
    borderRadius: 10,
    padding: 12,
    fontSize: 16,
    marginBottom: 16,
  },
  button: {
    backgroundColor: "#256B53",
    padding: 14,
    borderRadius: 10,
    alignItems: "center",
  },
  buttonRow: {
    flexDirection: "row",
    gap: 12,
    marginBottom: 8,
  },
  halfButton: {
    flex: 1,
  },
  cancelButton: {
    backgroundColor: "#CBD5E1",
    padding: 14,
    borderRadius: 10,
    alignItems: "center",
  },
  cancelButtonText: {
    color: "#172E29",
    fontWeight: "bold",
  },
  buttonText: {
    color: "#FFFFFF",
    fontWeight: "bold",
  },
  info: {
    marginTop: 20,
    color: "#475569",
  },
  message: {
    marginTop: 20,
    color: "#256B53",
  },
  adminSection: {
  marginTop: 30,
  paddingTop: 20,
  borderTopWidth: 1,
  borderTopColor: "#E2E8F0",
},

sectionTitle: {
  fontSize: 22,
  fontWeight: "bold",
  color: "#172E29",
  marginBottom: 16,
},

categoryRow: {
  flexDirection: "row",
  justifyContent: "space-between",
  alignItems: "center",
  paddingVertical: 14,
  borderBottomWidth: 1,
  borderBottomColor: "#E2E8F0",
},

categoryName: {
  fontSize: 16,
  fontWeight: "600",
  color: "#172E29",
},

categoryStatus: {
  marginTop: 4,
  color: "#64748B",
},

deactivateButton: {
  backgroundColor: "#B91C1C",
  paddingHorizontal: 12,
  paddingVertical: 8,
  borderRadius: 8,
},

deactivateButtonText: {
  color: "#FFFFFF",
  fontWeight: "bold",
},
activateButton: {
  backgroundColor: "#256B53",
  paddingHorizontal: 12,
  paddingVertical: 8,
  borderRadius: 8,
},
deleteUserButton: {
  backgroundColor: "#B91C1C",
  padding: 15,
  borderRadius: 10,
  alignItems: "center",
  marginBottom: 20,
},
});