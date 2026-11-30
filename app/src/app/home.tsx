import { useEffect, useState } from "react";
import { Button, Platform, StyleSheet, ScrollView, Text, View, TextInput } from "react-native";
import { useRouter } from "expo-router";

import * as SecureStore from "expo-secure-store";

const API_URL = process.env.EXPO_PUBLIC_API_URL ?? (Platform.OS === 'android' ? 'http://10.0.2.2:8080': 'http://localhost:8080');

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

type Paycheck = {
    id: number;
    paycheckAmount: number;
    savingsPercent: number;
    userId: number;
};

type Financials = {
    id: number;
    paycheckId: number;
    categoryId: number;
    setAmount: number;
};

type Expense = {
    id: number;
    financialId: number;
    amount: number;
    description: string;
}

// This is a function from Ann's original sign out button
async function clearSession() {
    if (Platform.OS === "web") {
        localStorage.removeItem("app_jwt");
        localStorage.removeItem("app_user");
    } else {
        await SecureStore.deleteItemAsync("app_jwt");
        await SecureStore.deleteItemAsync("app_user");
    }
}

async function getUser(): Promise<User | null> {
  const userJson =
    Platform.OS === "web"
      ? localStorage.getItem("app_user")
      : await SecureStore.getItemAsync("app_user");

  return userJson ? JSON.parse(userJson) : null;
}

async function getToken(): Promise<string | null> {
    if (Platform.OS === "web") {
        return localStorage.getItem("app_jwt");
    }
    return SecureStore.getItemAsync("app_jwt");
}

export default function HomePage() {
    const router = useRouter();
    const [user, setUser] = useState<User | null>(null);
    const [checkAuthorization, setCheckAuthorization] = useState(true);
    const [categories, setCategories] = useState<Category[]>([]);
    const [paycheck, setPaycheck] = useState<Paycheck | null>(null);
    const [paycheckAmount, setPaycheckAmount] = useState('');
    const [savingsPercent, setSavingsPercent] = useState('');
    const [financials, setFinancials] = useState<Financials[]>([]);
    const [expenses, setExpenses] = useState<Expense[]>([]);
    const [error, setError] = useState('');

    // This should check to make sure the user is logged in and redirect them to the sign in if not
    useEffect(() => {
        async function checkAuth() {
            try{
                setError('');
                const token = await getToken();
                // If there's no token
                if(!token){
                    setError('You must be signed in.')
                    router.replace('/');
                    return;
                }
                const savedUser = await getUser();
                // If there's no user
                if(!savedUser){
                    setError('You must have a valid profile.')
                     router.replace('/');
                     return;
                }
                setUser(savedUser);

                // Loads the information for the homepage
                const [_, savedPaycheck] = await Promise.all([
                    fetchCategories(),
                    fetchPaycheck(),
                ]);

                if (savedPaycheck) {
                    const savedFinancial = await fetchFinancials();

                    if (savedFinancial){
                        await fetchExpenses(savedFinancial);
                    }
                }

                setCheckAuthorization(false);
            } catch(err){
                setError('Unable to verify session.');
                router.replace('/');
            }
        }
        checkAuth();
    }, []);

    // This is a function from Ann's original sign out button
    const signOut = async () => {
        await clearSession();
        setUser(null);
        router.replace('/');
    };

    // This brings the user to the profile screen when one is made
    const goToProfile = async () => {
        //router.replace('/pageName');
    };

    // This gets the categories
    async function fetchCategories(){
        try{
            const token = await getToken();
            if(!token){
                router.replace('/');
                return;
            }

            const response = await fetch(
              `${API_URL}/api/v1/categories?activeOnly=true&size=100`,
             {
                headers: {
                    Authorization: `Bearer ${token}`,
                },
             }
            );

            if(!response.ok){
                throw new Error('Failed to retrieve categories.');
            }

            const data = await response.json();
            setCategories(data.content);
        } catch(err){
            setError('Unable to load categories.');
        }
    }

    // Fetches the paycheck for the financial information, and checks if there is a paycheck at all
    async function fetchPaycheck(): Promise<Paycheck | null>{
        try{
            const token = await getToken();
            if(!token){
                router.replace('/');
                return null;
            }

            const response = await fetch(
                `${API_URL}/api/v1/user/me/paycheck`,
                {
                    method: 'GET',
                    headers: {
                        Authorization: `Bearer ${token}`
                    }
                }
            );

            if(response.status === 401){
                setError('Your session has expired. Please sign in again.');
                router.replace('/');
                return null;
            }

            if(response.status === 404){
                setError('No paycheck available, please enter in your paycheck information.');
                router.replace('/landing');
                return null;
            }

            if(!response.ok){
                setError('Unable to retrieve your paycheck.');
                return null;
            }
            const data = await response.json();
            setPaycheck(data);
            return data;
        } catch(err){
            setError('Unable to connect to server. Please try again.');
            return null;
        }
    }

    // Fetches the financial information from the paycheck
    async function fetchFinancials(): Promise<Financials[] | null>{
        try{
           const token = await getToken();
           if(!token){
               router.replace('/');
               return null;
           }

           const response = await fetch(
                `${API_URL}/api/v1/user/me/paycheck/financials`,
                {
                    method: 'GET',
                    headers: {
                        Authorization: `Bearer ${token}`
                    }
                }
           );

            if(!response.ok){
                setError('Unable to retrieve your financials.');
                return null;
            }

            const data = await response.json();
            setFinancials(data);
            return data;
        } catch(err){
            setError('Unable to connect to server. Please try again.');
            return null;
        }
    }

    // Fetches the expense information from the financials
    async function fetchExpenses(financialsToLoad: Financials[]){
        try{
            const token = await getToken();
            if(!token){
                router.replace('/');
                return;
            }

            const results = await Promise.all(
                financialsToLoad.map(async(financial) => {
                    const response = await fetch(
                        `${API_URL}/api/v1/user/me/paycheck/financials/${financial.id}/expenses`,
                        {
                            method: 'GET',
                            headers: {
                                Authorization: `Bearer ${token}`
                            }
                        }
                    );

                    if(!response.ok){
                        throw new Error('Unable to retrieve your expenses.');
                    }

                    const data: Expense[] = await response.json();
                    return data;
                })
            );
            setExpenses(results.flat());
        } catch(err){
            setError('Unable to retrieve your expenses.')
        }
    }

    async function updatePaycheck(){
        setError('');
        const newPaycheck = paycheckAmount.trim() === ''
            ? null : Number(paycheckAmount);
        const newSavings = savingsPercent.trim() === ''
            ? null : Number(savingsPercent);

        if(newPaycheck === null && newSavings === null){
            setError('Please enter at least one value to update paycheck information.');
            return;
        }

        if (newPaycheck !== null &&
            (!Number.isFinite(newPaycheck) || newPaycheck <= 0)) {
            setError('Paycheck amount must be greater than zero.');
            return;
        }

        if (newPaycheck !== null &&
            newPaycheck > 9999999999.99){
            setError('Paycheck amount is too large.');
            return;
        }

        if (newSavings !== null &&
            (!Number.isFinite(newSavings) || newSavings < 0 || newSavings > 100)) {
            setError('Savings percentage must be between 0 and 100.');
            return;
        }

        const updateData: {
            paycheckAmount?: number;
            savingsPercent?: number;
        } = {};

        if (newPaycheck !== null) {
            updateData.paycheckAmount = newPaycheck;
        }

        if (newSavings !== null) {
            updateData.savingsPercent = newSavings;
        }

        try {
            const token = await getToken();
            if (!token) {
                router.replace('/');
                return;
            }

            const response = await fetch(
                `${API_URL}/api/v1/user/me/paycheck`,
                {
                    method: 'PATCH',
                    headers: {
                        Authorization: `Bearer ${token}`,
                        'Content-Type': 'application/json',
                    },
                    body: JSON.stringify(updateData),
                }
            );

            if(!response.ok){
                throw new Error('Unable to update your paycheck information.');
            }

            const updatedPaycheck = await fetchPaycheck();
            if (updatedPaycheck) {
                setPaycheckAmount('');
                setSavingsPercent('');
            }
        } catch(err){
            setError(
                err instanceof Error
                    ? err.message : 'Unable to update your paycheck information.'
            );
        }
    }

    // This basically makes sure the only financials we use and show are ones in active categories
    const activeFinancials = financials.filter((financial) =>
        categories.some((category) =>
            category.id === financial.categoryId
        )
    );

    // This should give the category names for each financial allocation
    function getCategoryName(categoryId: number){
        const category = categories.find(
            (category) => category.id === categoryId
        );

        return category ? category.name : 'Unknown Category';
    }

    // Finds the amount of money saved in a paycheck
    const savingsAmount = paycheck
        ? paycheck.paycheckAmount * (paycheck.savingsPercent / 100)
        : 0;

    // Finds remaining budget after savings
    const availableBudget = paycheck
        ? paycheck.paycheckAmount - savingsAmount
        : 0;

    // Finds total amount in each financial allocation
    const totalFinancials = activeFinancials.reduce(
        (total, financial) => total + financial.setAmount,
        0
    );
    // Subtracts that total amount from the budget
    const remainingBudget = availableBudget - totalFinancials;

    return(
        <ScrollView style={styles.screen} contentContainerStyle={[styles.container]} keyboardShouldPersistTaps="handled">
        {checkAuthorization ? (
            <Text> Loading your budget... </Text>
        ) : (
            <>
            {error !== '' && (
                <Text>Error: {error}</Text>
            )}
            {user && (
                <Text>
                    Welcome {user.displayName}!
                </Text>
            )}
            <View style={{ flexDirection: 'row', gap: 10 }}>
                <Button title = "Sign Out" onPress = {signOut}/>
                <Button title = "Edit Profile" onPress = {goToProfile}/>
            </View>
            {paycheck && (
                <Text>
                    Your current paycheck is ${paycheck.paycheckAmount.toFixed(2)} and your current savings percentage is {paycheck.savingsPercent}%.
                </Text>
            )}

            <Text>
                Your budget after savings is ${availableBudget.toFixed(2)}. You're planning to put ${savingsAmount.toFixed(2)} into savings.
            </Text>
            <Text>
                Update paycheck Information:
            </Text>
            <View style={styles.rowContainer}>
                <View style={styles.inputGroup}>
                    <Text>Change paycheck amount</Text>
                    <TextInput
                        style={styles.input}
                        placeholder="Enter new paycheck amount (optional)"
                        placeholderTextColor="#64748B"
                        keyboardType="decimal-pad"
                        value={paycheckAmount}
                        onChangeText={setPaycheckAmount}
                    />
                </View>
                <View style={styles.inputGroup}>
                    <Text>Change savings percentage</Text>
                    <TextInput
                        style={styles.input}
                        placeholder="Enter new savings percentage (optional)"
                        placeholderTextColor="#64748B"
                        keyboardType="decimal-pad"
                        value={savingsPercent}
                        onChangeText={setSavingsPercent}
                    />
                </View>
            </View>
            <Button title = "Save Changes" onPress = {updatePaycheck} />
            {/* I want to put 2 buttons or inputs that let the user change their paycheck or savings amount if they made a mistake */}

            <Text>
                After your current inputted financial allocations, your budget remains at: ${remainingBudget.toFixed(2)}
            </Text>

            {/* - Need buttons that allow user to change those financial allocations
             - Need buttons that allow user to delete or change an allocation or expense
             - I would need a way to validate it all too probably, to make sure we don't go beyond the paycheck amount?*/}

            <Text>
                Your total budgeted finances are: ${totalFinancials.toFixed(2)}.
                Your largest spending category is (name of category)
            </Text>
            <Text> Your current financial allocations and expenses for each spending category are: </Text>
            {activeFinancials.map((financial) => {
                const categoryExpenses = expenses.filter(
                    (expense) => expense.financialId === financial.id
                );
                return(
                    <View key={financial.id}>
                        <Text>
                            {getCategoryName(financial.categoryId)}
                        </Text>

                        <Text>
                            Budget: ${financial.setAmount.toFixed(2)}
                        </Text>

                        {categoryExpenses.length === 0 ? (
                            <Text>
                                No expenses recorded yet.
                            </Text>
                        ) : (
                            categoryExpenses.map((expense) =>(
                                <View key={expense.id}>
                                    <Text>
                                        {expense.description}
                                    </Text>
                                    <Text>
                                        ${expense.amount.toFixed(2)}
                                    </Text>
                                </View>
                            ))
                        )}
                    </View>
                );
            })}
            </>
        )}
        </ScrollView>
    );
}

const styles = StyleSheet.create({
    container: {
        flexGrow: 1,
        padding: 20,
        justifyContent: 'center',
        alignItems: 'center',
    },
    screen:{
        backgroundColor: '#F1F5F9',
        flex: 1,
    },
    rowContainer: {
        flexDirection: 'row',
        gap: 16,
      },
      inputGroup: {
        flex: 1,
        gap: 6,
      },
      input: {
        borderWidth: 1,
        borderColor: '#ccc',
        borderRadius: 6,
        padding: 8,
      },
});