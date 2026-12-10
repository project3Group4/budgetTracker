import { useEffect, useState } from "react";
import {Alert, Platform, Pressable, StyleSheet, ScrollView, Text, View, TextInput, useWindowDimensions} from "react-native";
import { useRouter } from "expo-router";

import * as SecureStore from "expo-secure-store";

const API_URL =
  Platform.OS === "android"
    ? process.env.EXPO_PUBLIC_ANDROID_API_URL ??
      "http://10.0.2.2:8080"
    : process.env.EXPO_PUBLIC_API_URL ??
      "http://localhost:8080";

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
    const [error, setErrorState] = useState('');

    function setError(message: string) {
        setErrorState(message);

        if (!message) return;

        if (Platform.OS === 'web') {
            window.alert(message);
        } else {
            Alert.alert('Something went wrong', message);
        }
    }

    const [paycheckAmount, setPaycheckAmount] = useState('');
    const [savingsPercent, setSavingsPercent] = useState('');

    const [editFinancialAmounts, setEditFinancialAmounts] = useState<Record<number, string>>({});

    const [newExpenseAmounts, setNewExpenseAmounts] = useState<Record<number, string>>({});
    const [newExpenseDescriptions, setNewExpenseDescriptions] = useState<Record<number, string>>({});

    const [editExpenseAmounts, setEditExpenseAmounts] = useState<Record<number, string>>({});
    const [editExpenseDescriptions, setEditExpenseDescriptions] = useState<Record<number, string>>({});

    const { width } = useWindowDimensions();
    const isSmallScreen = width < 600;

    const [showNewFinancial, setShowNewFinancial] = useState(false);
    const [showCategoryDropdown, setShowCategoryDropdown] = useState(false);
    const [newFinancialCategory, setNewFinancialCategory] = useState<number | null>(null);
    const [newFinancialAmount, setNewFinancialAmount] = useState("");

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

    // creates a new financial allocation
    async function createFinancialAllocation() {
        setError('');

        const amount = Number(newFinancialAmount);

        if (newFinancialCategory === null) {
            setError('Please select a category.');
            return;
        }

        if (
            newFinancialAmount.trim() === '' ||
            !Number.isFinite(amount) ||
            amount <= 0
        ) {
            setError('Allocation amount must be greater than zero.');
            return;
        }

        try {
            const token = await getToken();

            if (!token) {
                router.replace('/');
                return;
            }

            const response = await fetch(
                `${API_URL}/api/v1/user/me/paycheck/financials`,
                {
                    method: 'POST',
                    headers: {
                        Authorization: `Bearer ${token}`,
                        'Content-Type': 'application/json',
                    },
                    body: JSON.stringify({
                        categoryId: newFinancialCategory,
                        setAmount: amount,
                    }),
                }
            );

            if (!response.ok) {
                const message = await response.text();
                throw new Error(message || 'Unable to create financial allocation.');
            }

            const updatedFinancials = await fetchFinancials();

            if (updatedFinancials) {
                await fetchExpenses(updatedFinancials);
            }

            // Clear the temporary card after successfully saving
            setShowNewFinancial(false);
            setShowCategoryDropdown(false);
            setNewFinancialCategory(null);
            setNewFinancialAmount('');

        } catch (err) {
            setError(
                err instanceof Error
                    ? err.message
                    : 'Unable to create financial allocation.'
            );
        }
    }

    // Deletes financial
        async function deleteFinancial(financialId: number){
            setError('');

            try{
                const token = await getToken();
                if(!token) {
                    router.replace('/');
                    return;
                }

                const response = await fetch(
                    `${API_URL}/api/v1/user/me/paycheck/financials/${financialId}`,
                    {
                        method: 'DELETE',
                        headers: {
                            Authorization: `Bearer ${token}`,
                        },
                    }
                );

                if(!response.ok){
                    throw new Error('Unable to delete financial allocation.');
                }

                await fetchExpenses(financials);
            } catch(err){
                setError(err instanceof Error ? err.message : 'Unable to delete financial allocation.')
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

    // helper function to make a confirm delete alert
    function confirmDelete(
        title: string,
        message: string,
        onConfirm: () => void
    ) {
        if (Platform.OS === 'web') {
            if (window.confirm(message)) {
                onConfirm();
            }
            return;
        }

        Alert.alert(title,message,[{text: 'Cancel', style: 'cancel',},{text: 'Delete', style: 'destructive', onPress: onConfirm,},]);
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

    const availableCategories = categories.filter(
        (category) =>
            category.is_active &&
            !financials.some(
                (financial) => financial.categoryId === category.id
            )
    );


return (
    <ScrollView
        style={styles.screen}
        contentContainerStyle={[
            styles.container,
            isSmallScreen && styles.mobileContainer
        ]}
        keyboardShouldPersistTaps="handled"
    >
        {checkAuthorization ? (
            <Text style={styles.info}>Loading your budget...</Text>
        ) : (
            <View style={[
                styles.card,
                isSmallScreen && styles.mobileCard
            ]}>

                {/* HEADER */}
                <View style={styles.header}>
                    <Text style={styles.title}>
                        Welcome <Text style={styles.highlightText}>{user?.displayName}</Text>!
                    </Text>
                    <Text style={styles.subtitle}>
                        Here's your financial overview.
                    </Text>
                </View>

                {/* NAVIGATION BUTTONS */}
                <View style={styles.buttonRow}>
                    <Pressable
                        style={[styles.button, styles.halfButton]}
                        onPress={goToProfile}
                    >
                        <Text style={styles.buttonText}>Edit Profile</Text>
                    </Pressable>

                    <Pressable
                        style={[styles.cancelButton, styles.halfButton]}
                        onPress={signOut}
                    >
                        <Text style={styles.cancelButtonText}>Sign Out</Text>
                    </Pressable>
                </View>

                {/* ERROR MESSAGE */}
                {error !== '' && (
                    <Text style={styles.error}>{error}</Text>
                )}

                {/* BUDGET OVERVIEW */}
                <View style={styles.section}>
                    <Text style={styles.sectionTitle}>
                        Budget Overview
                    </Text>

                    {paycheck && (
                        <Text style={styles.info}>
                            Your current paycheck is <Text style={styles.highlightText}>${paycheck.paycheckAmount.toFixed(2)}</Text> and your
                            savings percentage is <Text style={styles.highlightText}>{paycheck.savingsPercent}%</Text>.
                        </Text>
                    )}

                    <View style={styles.summaryBox}>
                        <Text style={styles.summaryLabel}>
                            Available Budget
                        </Text>
                        <Text style={styles.summaryAmount}>
                            ${availableBudget.toFixed(2)}
                        </Text>
                    </View>

                    <View style={styles.summaryRow}>
                        <View style={styles.summaryItem}>
                            <Text style={styles.info}>Savings</Text>
                            <Text style={styles.summaryValue}>
                                ${savingsAmount.toFixed(2)}
                            </Text>
                        </View>

                        <View style={styles.summaryItem}>
                            <Text style={styles.info}>Allocated</Text>
                            <Text style={styles.summaryValue}>
                                ${totalFinancials.toFixed(2)}
                            </Text>
                        </View>

                        <View style={styles.summaryItem}>
                            <Text style={styles.info}>Spent</Text>
                            <Text style={styles.summaryValue}>
                                ${totalExpenses.toFixed(2)}
                            </Text>
                        </View>
                    </View>

                    <Text style={styles.info}>
                        Remaining unallocated budget: <Text style={styles.highlightText}>${remainingBudget.toFixed(2)}</Text>
                    </Text>

                    <Text style={styles.info}>
                        Largest spending category: <Text style={styles.highlightText}>{
                            largestSpendingCategory.categoryId === -1 ||
                            largestSpendingCategory.totalSpent === 0
                                ? 'None yet'
                                : getCategoryName(largestSpendingCategory.categoryId)
                        } ${largestSpendingCategory.totalSpent.toFixed(2)}</Text>
                    </Text>
                </View>

                {/* PAYCHECK EDITING */}
                <View style={styles.section}>
                    <Text style={styles.sectionTitle}>
                        Update Paycheck Information
                    </Text>

                    <Text style={styles.label}>
                        Change paycheck amount
                    </Text>
                    <TextInput
                        style={styles.input}
                        placeholder="Enter new paycheck amount (optional)"
                        placeholderTextColor="#64748B"
                        keyboardType="decimal-pad"
                        value={paycheckAmount}
                        onChangeText={setPaycheckAmount}
                    />

                    <Text style={styles.label}>
                        Change savings percentage
                    </Text>
                    <TextInput
                        style={styles.input}
                        placeholder="Enter new savings percentage (optional)"
                        placeholderTextColor="#64748B"
                        keyboardType="decimal-pad"
                        value={savingsPercent}
                        onChangeText={setSavingsPercent}
                    />

                    <Pressable
                        style={styles.button}
                        onPress={updatePaycheck}
                    >
                        <Text style={styles.buttonText}>
                            Save Changes
                        </Text>
                    </Pressable>
                </View>

                {/* CATEGORY ALLOCATIONS AND EXPENSES */}
                <View style={styles.section}>
                    <Text style={styles.sectionTitle}>
                        Spending Categories
                    </Text>

                    <Text style={styles.info}>
                        Manage your allocations and track expenses below.
                    </Text>

                    {activeFinancials.map((financial, index) => {
                        const categoryExpenses = expenses.filter(
                            (expense) => expense.financialId === financial.id
                        );

                        const totalCategoryExpenses = categoryExpenses.reduce(
                            (total, expense) => total + expense.amount, 0
                        );

                        const remainingCategoryBudget =
                            financial.setAmount - totalCategoryExpenses;

                        return (
                            <View key={financial.id} style={[styles.categoryCard, {backgroundColor: index % 2 === 0 ? '#F8FAFC' : '#E4E8ED'}]}>

                                <Text style={styles.categoryTitle}>
                                    {getCategoryName(financial.categoryId)}
                                </Text>

                                <View style={styles.summaryRow}>
                                    <View style={styles.summaryItem}>
                                        <Text style={styles.info}>Budget</Text>
                                        <Text style={styles.summaryValue}>
                                            ${financial.setAmount.toFixed(2)}
                                        </Text>
                                    </View>

                                    <View style={styles.summaryItem}>
                                        <Text style={styles.info}>Spent</Text>
                                        <Text style={styles.summaryValue}>
                                            ${totalCategoryExpenses.toFixed(2)}
                                        </Text>
                                    </View>

                                    <View style={styles.summaryItem}>
                                        <Text style={styles.info}>Remaining</Text>
                                        <Text style={styles.summaryValue}>
                                            ${remainingCategoryBudget.toFixed(2)}
                                        </Text>
                                    </View>
                                </View>
                                <Pressable
                                    style={styles.deleteButton}
                                    onPress={() =>
                                        confirmDelete(
                                            'Delete Allocation',
                                            'Are you sure you want to delete this financial allocation?',
                                            () => deleteFinancial(financial.id)
                                        )
                                    }
                                    >
                                    <Text style={styles.buttonText}>
                                        Delete Financial Allocation
                                    </Text>
                                </Pressable>

                                {/* EDIT ALLOCATION */}
                                <Text style={styles.label}>
                                    Edit allocation amount
                                </Text>

                                <TextInput
                                    style={styles.input}
                                    placeholder="Enter new allocation amount"
                                    placeholderTextColor="#64748B"
                                    keyboardType="decimal-pad"
                                    value={editFinancialAmounts[financial.id] ?? ''}
                                    onChangeText={(value) =>
                                        handleEditFinancialAmount(financial.id, value)
                                    }
                                />

                                <Pressable
                                    style={styles.button}
                                    onPress={() => updateFinancial(financial.id)}
                                >
                                    <Text style={styles.buttonText}>
                                        Update Allocation
                                    </Text>
                                </Pressable>

                                {/* EXPENSE LIST */}
                                <View style={styles.subsection}>
                                    <Text style={styles.sectionTitle}>
                                        Expenses
                                    </Text>

                                    {categoryExpenses.length === 0 ? (
                                        <Text style={styles.info}>
                                            No expenses recorded yet.
                                        </Text>
                                    ) : (
                                        categoryExpenses.map((expense) => (
                                            <View
                                                key={expense.id}
                                                style={styles.expenseCard}
                                            >
                                                <Text style={styles.categoryName}>
                                                    {expense.description || 'Unnamed expense'}
                                                </Text>

                                                <Text style={styles.summaryValue}>
                                                    ${expense.amount.toFixed(2)}
                                                </Text>

                                                <Pressable
                                                    style={styles.deleteButton}
                                                    onPress={() =>
                                                        confirmDelete(
                                                            'Delete Expense',
                                                            'Are you sure you want to delete this expense?',
                                                            () => deleteExpense(financial.id, expense.id)
                                                        )
                                                    }
                                                >
                                                    <Text style={styles.buttonText}>
                                                        Delete Expense
                                                    </Text>
                                                </Pressable>

                                                <Text style={styles.label}>
                                                    Edit expense information
                                                </Text>

                                                <TextInput
                                                    style={styles.input}
                                                    placeholder="New expense amount (optional)"
                                                    placeholderTextColor="#64748B"
                                                    keyboardType="decimal-pad"
                                                    value={editExpenseAmounts[expense.id] ?? ''}
                                                    onChangeText={(value) =>
                                                        handleEditExpenseAmounts(expense.id, value)
                                                    }
                                                />

                                                <TextInput
                                                    style={styles.input}
                                                    placeholder="New expense description (optional)"
                                                    placeholderTextColor="#64748B"
                                                    value={editExpenseDescriptions[expense.id] ?? ''}
                                                    onChangeText={(value) =>
                                                        handleEditExpenseDescriptions(expense.id, value)
                                                    }
                                                />

                                                <Pressable
                                                    style={styles.button}
                                                    onPress={() =>
                                                        updateExpense(financial.id, expense.id)
                                                    }
                                                >
                                                    <Text style={styles.buttonText}>
                                                        Save Changes
                                                    </Text>
                                                </Pressable>
                                            </View>
                                        ))
                                    )}
                                </View>

                                {/* CREATE EXPENSE */}
                                <View style={styles.subsection}>
                                    <Text style={styles.sectionTitle}>
                                        Add an Expense
                                    </Text>

                                    <TextInput
                                        style={styles.input}
                                        placeholder="Expense amount"
                                        placeholderTextColor="#64748B"
                                        keyboardType="decimal-pad"
                                        value={newExpenseAmounts[financial.id] ?? ''}
                                        onChangeText={(value) =>
                                            handleNewExpenseAmount(financial.id, value)
                                        }
                                    />

                                    <TextInput
                                        style={styles.input}
                                        placeholder="Expense description (optional)"
                                        placeholderTextColor="#64748B"
                                        value={newExpenseDescriptions[financial.id] ?? ''}
                                        onChangeText={(value) =>
                                            handleNewExpenseDescription(financial.id, value)
                                        }
                                    />

                                    <Pressable
                                        style={styles.button}
                                        onPress={() => createExpense(financial.id)}
                                    >
                                        <Text style={styles.buttonText}>
                                            Create Expense
                                        </Text>
                                    </Pressable>
                                </View>

                            </View>
                        );
                    })}

                {/* Add allocation */}
                <View style={styles.categoryCard}>
                    <Text style={styles.categoryTitle}>Add an allocation</Text>

                    {!showNewFinancial ? (
                        <Pressable
                            style={styles.button}
                            onPress={() => setShowNewFinancial(true)}
                        >
                            <Text style={styles.buttonText}>+ Add category</Text>
                        </Pressable>
                    ) : (
                        <>
                            {/* Category dropdown */}
                            <Pressable
                                style={styles.input}
                                onPress={() => setShowCategoryDropdown(!showCategoryDropdown)}
                            >
                                <Text>
                                    {newFinancialCategory !== null
                                        ? getCategoryName(newFinancialCategory)
                                        : "Select a category"}
                                </Text>
                            </Pressable>

                            {showCategoryDropdown && (
                                <View>
                                    {availableCategories.map((category) => (
                                        <Pressable
                                            key={category.id}
                                            style={styles.input}
                                            onPress={() => {
                                                setNewFinancialCategory(category.id);
                                                setShowCategoryDropdown(false);
                                            }}
                                        >
                                            <Text>{category.name}</Text>
                                        </Pressable>
                                    ))}

                                    {availableCategories.length === 0 && (
                                        <Text style={styles.info}>
                                            All available categories already have allocations.
                                        </Text>
                                    )}
                                </View>
                            )}

                            {/* Temporary category card */}
                            {newFinancialCategory !== null && (
                                <View style={styles.categoryCard}>
                                    <Text style={styles.categoryTitle}>
                                        {getCategoryName(newFinancialCategory)}
                                    </Text>

                                    <Text style={styles.label}>Allocation amount</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={newFinancialAmount}
                                        onChangeText={setNewFinancialAmount}
                                        placeholder="Enter amount"
                                        keyboardType="decimal-pad"
                                    />

                                    <Pressable
                                        style={styles.button}
                                        onPress={createFinancialAllocation}
                                    >
                                        <Text style={styles.buttonText}>Save allocation</Text>
                                    </Pressable>
                                </View>
                            )}

                            <Pressable
                                onPress={() => {
                                    setShowNewFinancial(false);
                                    setShowCategoryDropdown(false);
                                    setNewFinancialCategory(null);
                                    setNewFinancialAmount("");
                                }}
                            >
                                <Text style={styles.info}>Cancel</Text>
                            </Pressable>
                        </>
                    )}
                </View>

                </View>
            </View>
        )}
    </ScrollView>
);

}


const styles = StyleSheet.create({
    screen: {
        flex: 1,
        backgroundColor: '#F1F5F9',
    },

    container: {
        flexGrow: 1,
        padding: 24,
        alignItems: 'center',
    },

    mobileContainer: {
        padding: 10,
    },

    card: {
        width: '100%',
        maxWidth: 550,
        alignSelf: 'center',
        padding: 25,
        borderRadius: 20,
        backgroundColor: '#FFFFFF',
        borderWidth: 1,
        borderColor: '#E2E8F0',
    },

    mobileCard: {
        padding: 15,
        borderRadius: 15,
    },

    header: {
        marginBottom: 20,
    },

    title: {
        fontSize: 30,
        fontWeight: 'bold',
        color: '#172E29',
        marginBottom: 8,
    },

    subtitle: {
        fontSize: 18,
        color: '#256B53',
        fontWeight: '600',
    },

    section: {
        borderTopWidth: 1,
        borderTopColor: '#E2E8F0',
        paddingTop: 20,
        marginTop: 25,
    },

    sectionTitle: {
        fontSize: 20,
        fontWeight: '600',
        color: '#172E29',
        marginBottom: 12,
    },

    info: {
        fontSize: 15,
        color: '#64748B',
        marginTop: 8,
        lineHeight: 21,
    },

    label: {
        fontSize: 15,
        fontWeight: '500',
        color: '#334155',
        marginTop: 15,
        marginBottom: 8,
    },

    input: {
        backgroundColor: '#F8FAFC',
        borderWidth: 1,
        borderColor: '#CBD5E1',
        borderRadius: 10,
        paddingHorizontal: 15,
        paddingVertical: 10,
        fontSize: 15,
        color: '#172E29',
        minHeight: 48,
        marginBottom: 10,
    },

    buttonRow: {
        flexDirection: 'row',
        gap: 12,
        marginBottom: 10,
    },

    halfButton: {
        flex: 1,
    },

    button: {
        backgroundColor: '#256B53',
        padding: 14,
        borderRadius: 10,
        alignItems: 'center',
        justifyContent: 'center',
        minHeight: 48,
    },

    buttonText: {
        color: '#FFFFFF',
        fontWeight: '600',
        fontSize: 15,
    },

    cancelButton: {
        backgroundColor: '#CBD5E1',
        padding: 14,
        borderRadius: 10,
        alignItems: 'center',
        justifyContent: 'center',
        minHeight: 48,
    },

    cancelButtonText: {
        color: '#172E29',
        fontWeight: 'bold',
        fontSize: 15,
    },

    summaryBox: {
        backgroundColor: '#F0F7F3',
        borderRadius: 12,
        padding: 20,
        marginTop: 15,
        marginBottom: 12,
    },

    summaryLabel: {
        color: '#256B53',
        fontSize: 16,
        fontWeight: '600',
    },

    summaryAmount: {
        fontSize: 30,
        fontWeight: 'bold',
        color: '#172E29',
        marginTop: 5,
    },

    summaryRow: {
        flexDirection: 'row',
        flexWrap: 'wrap',
        gap: 12,
        marginVertical: 12,
    },

    summaryItem: {
        flex: 1,
        minWidth: 85,
        backgroundColor: '#F8FAFC',
        borderRadius: 10,
        padding: 12,
        borderWidth: 1,
        borderColor: '#E2E8F0',
    },

    summaryValue: {
        fontSize: 17,
        fontWeight: 'bold',
        color: '#172E29',
        marginTop: 5,
    },

    categoryCard: {
        backgroundColor: '#F8FAFC',
        borderWidth: 1,
        borderColor: '#E2E8F0',
        borderRadius: 15,
        padding: 18,
        marginTop: 18,
    },

    categoryTitle: {
        fontSize: 20,
        fontWeight: 'bold',
        color: '#172E29',
        marginBottom: 10,
    },

    subsection: {
        borderTopWidth: 1,
        borderTopColor: '#E2E8F0',
        paddingTop: 15,
        marginTop: 20,
    },

    expenseCard: {
        backgroundColor: '#FFFFFF',
        borderWidth: 1,
        borderColor: '#E2E8F0',
        borderRadius: 10,
        padding: 15,
        marginTop: 12,
    },

    deleteButton: {
        backgroundColor: '#B91C1C',
        padding: 12,
        borderRadius: 8,
        alignItems: 'center',
        marginTop: 10,
    },

    error: {
        color: '#B91C1C',
        fontSize: 14,
        marginTop: 10,
    },

    summaryText: {
        color: '#64748B',
    },

    highlightText: {
        color: '#256B53',
        fontWeight: 'bold',
    },
});