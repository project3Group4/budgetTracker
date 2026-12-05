import { useEffect, useState } from "react";
import { Button, Platform, StyleSheet, ScrollView, Text, View, TextInput } from "react-native";
import { useRouter } from "expo-router";

import * as SecureStore from "expo-secure-store";

const API_URL =
  Platform.OS === 'android'
    ? process.env.EXPO_PUBLIC_ANDROID_API_URL ?? 'http://10.0.2.2:8080'
    : process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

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
    const [financials, setFinancials] = useState<Financials[]>([]);
    const [expenses, setExpenses] = useState<Expense[]>([]);
    const [error, setError] = useState('');

    const [paycheckAmount, setPaycheckAmount] = useState('');
    const [savingsPercent, setSavingsPercent] = useState('');

    const [editFinancialAmounts, setEditFinancialAmounts] = useState<Record<number, string>>({});

    const [newExpenseAmounts, setNewExpenseAmounts] = useState<Record<number, string>>({});
    const [newExpenseDescriptions, setNewExpenseDescriptions] = useState<Record<number, string>>({});

    const [editExpenseAmounts, setEditExpenseAmounts] = useState<Record<number, string>>({});
    const [editExpenseDescriptions, setEditExpenseDescriptions] = useState<Record<number, string>>({});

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
        router.replace('/profile');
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

    // Function updates the paycheck amount and savings percent values if applicable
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

        // Checks if the other budgeting stuff doesnt go over when paycheck changes
        const proposedPaycheck = newPaycheck ?? paycheck?.paycheckAmount ?? 0;
        const proposedSavings = newSavings ?? paycheck?.savingsPercent ?? 0;

        const proposedAvailableBudget = proposedPaycheck * (1 - proposedSavings / 100);
        if (totalFinancials > proposedAvailableBudget) {
            setError('Your existing allocations exceed the proposed available budget.');
            return;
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

    // Function updates financial allocation amount
    async function updateFinancial(financialId: number){
        setError('');

        const amountInput = editFinancialAmounts[financialId] ?? '';
        const amount = Number(amountInput);

        if(amountInput.trim() === '' || !Number.isFinite(amount) || amount <= 0){
            setError('Allocation amount must be greater than zero.');
            return;
        }

        const financial = financials.find((item) => item.id === financialId);

        if(!financial){
            setError('Unable to find this financial allocation.');
            return;
        }

        // makes sure allocation doesnt go above paycheck
        const otherAllocations = activeFinancials.filter((item) => item.id !== financialId);
        const otherAllocationTotal = otherAllocations.reduce((total, item) => total + item.setAmount, 0);

        if(otherAllocationTotal + amount > availableBudget){
            setError('Your allocations exceeds your available budget.');
            return;
        }

        // makes sure allocation doesnt go below expenses
        const categoryExpenseTotal = expenses.filter((expense) => expense.financialId === financialId).reduce((total, expense) => total + expense.amount, 0);

        if(amount < categoryExpenseTotal){
            setError('Your allocation cannot go below your existing expenses.');
            return;
        }

        try{
            const token = await getToken();
            if(!token){
                router.replace('/');
                return;
            }

            const response = await fetch(
                `${API_URL}/api/v1/user/me/paycheck/financials/${financialId}`,
                {
                    method: 'PATCH',
                    headers: {
                        Authorization: `Bearer ${token}`,
                        'Content-Type': 'application/json',
                    },
                    body: JSON.stringify({setAmount: amount}),
                }
            );

            if(!response.ok){
                throw new Error('Unable to update financial allocation.');
            }

            await fetchFinancials();
            setEditFinancialAmounts((previous) => ({...previous, [financialId]: '',}));
        } catch(err){
            setError(err instanceof Error ? err.message : 'Unable to update financial allocation.');
        }
    }

    // This tries to create a new expense
    async function createExpense(financialId: number){
        setError('');

        const amountInput = newExpenseAmounts[financialId] ?? '';
        const description = newExpenseDescriptions[financialId] ?? '';

        const amount = Number(amountInput);

        const financial = financials.find((item) => item.id === financialId);

        if(!financial){
            setError('Unable to find this financial allocation.');
            return;
        }

        // finds the exisiting total expenses in the category
        const categoryExpenses = expenses.filter((expense) => expense.financialId === financialId);
        const totalCategoryExpenses = categoryExpenses.reduce((total, expense) => total + expense.amount, 0);
        const remainingCategoryBudget = financial.setAmount - totalCategoryExpenses;

        if (amountInput.trim() === '' || !Number.isFinite(amount) || amount <= 0) {
            setError('Expense amount must be greater than zero.');
            return;
        }

        if(amount > remainingCategoryBudget){
            setError('This expense exceeds the category budget.');
            return;
        }

        try{
            const token = await getToken();
            if (!token) {
                router.replace('/');
                return;
            }

            const response = await fetch(
                `${API_URL}/api/v1/user/me/paycheck/financials/${financialId}/expenses`,
                {
                    method: 'POST',
                    headers: {
                        Authorization: `Bearer ${token}`,
                        'Content-Type': 'application/json',
                    },
                    body: JSON.stringify({
                        amount: amount,
                        description: description,
                    }),
                }
            );

            if(!response.ok){
                throw new Error('Unable to create the new expense.');
            }

            await fetchExpenses(financials);

            setNewExpenseAmounts((previous) => ({...previous, [financialId]: '',}));
            setNewExpenseDescriptions((previous) => ({...previous, [financialId]: '',}));
        } catch(err){
            setError(err instanceof Error ? err.message : 'Unable to create the new expense.');
        }
    }

    // This tries to edit an existing expense
    async function updateExpense(financialId: number, expenseId: number){
        setError('');

        const amountInput = editExpenseAmounts[expenseId] ?? '';
        const description = editExpenseDescriptions[expenseId] ?? '';

        const financial = financials.find((item) => item.id === financialId);
        const existingExpense = expenses.find((item) => item.id === expenseId && item.financialId === financialId);

        if(!financial || !existingExpense){
            setError('Unable to find the expense.');
            return;
        }

        if(amountInput.trim() === '' && description.trim() === ''){
            setError('Please enter at least one value to update.');
            return;
        }

        const updateData: {amount?: number; description?: string;} = {};

        // checking if the amount input is valid
        if(amountInput.trim() !== ''){
            const amount = Number(amountInput);

            if(!Number.isFinite(amount) || amount <= 0){
                setError('Expense amount must be greater than zero.');
                return;
            }

            // excludes existing expenses and gets remaining amount for this expense
            const otherExpenses = expenses.filter((expense) => expense.financialId === financialId && expense.id !== expenseId);
            const totalOtherExpenses = otherExpenses.reduce((total, expense) => total + expense.amount, 0);
            const remainingForThisExpense = financial.setAmount - totalOtherExpenses;

            if(amount > remainingForThisExpense){
                setError('This expense exceeds the category budget.');
                return;
            }
            updateData.amount = amount;
        }
        if(description.trim() !== ''){
            updateData.description = description;
        }

        try{
            const token = await getToken();
            if (!token) {
                router.replace('/');
                return;
            }

            const response = await fetch(
                `${API_URL}/api/v1/user/me/paycheck/financials/${financialId}/expenses/${expenseId}`,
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
                throw new Error('Unable to update this expense.');
            }

            await fetchExpenses(financials);

            setEditExpenseAmounts((previous) => ({...previous, [expenseId]: '',}));
            setEditExpenseDescriptions((previous) => ({...previous, [expenseId]: '',}));
        } catch(err){
            setError(err instanceof Error ? err.message : 'Unable to update this expense.');
        }
    }

    // Deletes expenses
    async function deleteExpense(financialId: number, expenseId: number){
        setError('');

        try{
            const token = await getToken();
            if(!token) {
                router.replace('/');
                return;
            }

            const response = await fetch(
                `${API_URL}/api/v1/user/me/paycheck/financials/${financialId}/expenses/${expenseId}`,
                {
                    method: 'DELETE',
                    headers: {
                        Authorization: `Bearer ${token}`,
                    },
                }
            );

            if(!response.ok){
                throw new Error('Unable to delete expense.');
            }

            await fetchExpenses(financials);
        } catch(err){
            setError(err instanceof Error ? err.message : 'Unable to delete expense.')
        }
    }

    // handles editing a financial amount
    function handleEditFinancialAmount(financialId: number, value: string){
        setEditFinancialAmounts((previous) => ({...previous, [financialId]:value}));
    }

    // handles editing an expense amount
    function handleEditExpenseAmounts(expenseId: number, value: string){
        setEditExpenseAmounts((previous) => ({...previous, [expenseId]:value}));
    }

    // handles editing an expense description
    function handleEditExpenseDescriptions(expenseId: number, value: string){
        setEditExpenseDescriptions((previous) => ({...previous, [expenseId]:value}));
    }

    // handles making an expense amount
    function handleNewExpenseAmount(expenseId: number, value: string){
        setNewExpenseAmounts((previous) => ({...previous, [expenseId]:value}));
    }

    // handles making an expense description
    function handleNewExpenseDescription(expenseId: number, value: string){
        setNewExpenseDescriptions((previous) => ({...previous, [expenseId]:value}));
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

    // Finds total expenses in active categories
    const totalExpenses = activeFinancials.reduce((total, financial) => {
        const categoryTotal = expenses
            .filter((expense) => expense.financialId === financial.id)
            .reduce((sum, expense) => sum + expense.amount, 0);

        return total + categoryTotal;
    }, 0);

    // Finds top category by first finding value of each category then finding the highest one
    const categorySpending = activeFinancials.map((financial) => {
        const totalSpent = expenses
            .filter((expense) => expense.financialId === financial.id)
            .reduce((total, expense) => total + expense.amount, 0);

        return {
            categoryId: financial.categoryId,
            totalSpent: totalSpent,
        };
    });

    const largestSpendingCategory = categorySpending.reduce(
        (largest, current) =>
            current.totalSpent > largest.totalSpent ? current : largest,
        {categoryId: -1, totalSpent: 0}
    );

    return(
        <ScrollView style={styles.screen} contentContainerStyle={[styles.container]} keyboardShouldPersistTaps="handled">
        {checkAuthorization ? (
            <Text> Loading your budget... </Text>
        ) : (
            <View style={styles.container}>
            <>
            {error !== '' && (
                <Text>Error: {error}</Text>
            )}
            <View style={styles.card}>
            {user && (
                <View style={styles.center}>
                    <Text style={styles.title}>
                        Welcome {user.displayName}!
                    </Text>
                </View>
            )}
            <View style={styles.twoButtons}>
                <Button title = "Sign Out" color="#DC143C"  onPress = {signOut}/>
                <Button title = "Edit Profile" color="#FFA500" onPress = {goToProfile}/>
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
            <Button title = "Save Changes" color="#FFA500" onPress = {updatePaycheck} />

            <Text>
                After your current inputted financial allocations, your budget remains at: ${remainingBudget.toFixed(2)}
            </Text>

            <Text>
                Your total budgeted finances are: ${totalFinancials.toFixed(2)}. Your total spending is ${totalExpenses.toFixed(2)}.
            </Text>

            <Text>
                Your largest spending category is {
                    largestSpendingCategory.categoryId === -1 || largestSpendingCategory.totalSpent === 0
                    ? 'None yet' : getCategoryName(largestSpendingCategory.categoryId)}
                    {' '}(${largestSpendingCategory.totalSpent.toFixed(2)})
            </Text>
            <Text> Your current financial allocations and expenses for each spending category are: </Text>
            {activeFinancials.map((financial) => {
                const categoryExpenses = expenses.filter(
                    (expense) => expense.financialId === financial.id
                );
                const totalCategoryExpenses = categoryExpenses.reduce((total, expense) => total + expense.amount, 0);
                const remainingCategoryBudget = financial.setAmount - totalCategoryExpenses;

                return(
                    <View key={financial.id}>
                        <Text>
                            Category: {getCategoryName(financial.categoryId)}
                        </Text>

                        <Text>
                            Budget: ${financial.setAmount.toFixed(2)}
                        </Text>

                        <Text>
                            Edit allocation amount:
                        </Text>
                        <TextInput
                            style={styles.input}
                            placeholder="Enter new allocation amount"
                            placeholderTextColor="#64748B"
                            keyboardType="decimal-pad"
                            value={editFinancialAmounts[financial.id] ?? ''}
                            onChangeText={(value) => handleEditFinancialAmount(financial.id, value)}
                        />
                        <Button title="Update Allocation" color="#FFA500" onPress={() => updateFinancial(financial.id)} />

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
                                    <Button title="Delete Expense" color="#DC143C" onPress={() => deleteExpense(financial.id, expense.id)}/>
                                    <Text>
                                        Edit expense information
                                    </Text>
                                    <View style={styles.rowContainer}>
                                        <View style={styles.inputGroup}>
                                            <Text>Enter a new expense amount</Text>
                                            <TextInput
                                                style={styles.input}
                                                placeholder="Enter expense amount here (optional)"
                                                placeholderTextColor="#64748B"
                                                keyboardType="decimal-pad"
                                                value={editExpenseAmounts[expense.id] ?? ''}
                                                onChangeText={(value) => handleEditExpenseAmounts(expense.id, value)}
                                            />
                                        </View>
                                        <View style={styles.inputGroup}>
                                            <Text>Enter a new expense description</Text>
                                            <TextInput
                                                style={styles.input}
                                                placeholder="Enter an expense description (optional)"
                                                placeholderTextColor="#64748B"
                                                value={editExpenseDescriptions[expense.id] ?? ''}
                                                onChangeText={(value) => handleEditExpenseDescriptions(expense.id, value)}
                                            />
                                        </View>
                                    </View>
                                    <Button title = "Save Changes" color="#FFA500" onPress = {() => updateExpense(financial.id, expense.id)} />
                                </View>
                            ))
                        )}
                    <Text>
                        Add an expense
                    </Text>
                        <View style={styles.rowContainer}>
                            <View style={styles.inputGroup}>
                                <Text>Enter expense amount</Text>
                                <TextInput
                                    style={styles.input}
                                    placeholder="Enter expense amount here"
                                    placeholderTextColor="#64748B"
                                    keyboardType="decimal-pad"
                                    value={newExpenseAmounts[financial.id] ?? ''}
                                    onChangeText={(value) => handleNewExpenseAmount(financial.id, value)}
                                />
                            </View>
                            <View style={styles.inputGroup}>
                                <Text>Enter an expense description (optional)</Text>
                                <TextInput
                                    style={styles.input}
                                    placeholder="Enter an expense description (optional)"
                                    placeholderTextColor="#64748B"
                                    value={newExpenseDescriptions[financial.id] ?? ''}
                                    onChangeText={(value) => handleNewExpenseDescription(financial.id, value)}
                                />
                            </View>
                        </View>
                        <Button title = "Create Expense" onPress = {() => createExpense(financial.id)} />

                        <Text>
                            After your expenses, your remaining budget for this category is: ${remainingCategoryBudget.toFixed(2)}
                        </Text>
                        </View>
                );
            })}
            </View>
            </>
            </View>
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
    center: {
        flex: 1,
        alignItems: "center",
        justifyContent: "center",
      },
    twoButtons:{
        flexDirection: 'row',
        gap: 10,
        alignItems: "center",
        justifyContent: "center",
      },
    title: {
        fontSize: 30,
        fontWeight: "bold",
        color: "#172E29",
        marginBottom: 24,
      },
    card: {
        width: "100%",
        maxWidth: 550,
        alignSelf: "center",
        padding: 24,
        borderRadius: 20,
        backgroundColor: "#FFFFFF",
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