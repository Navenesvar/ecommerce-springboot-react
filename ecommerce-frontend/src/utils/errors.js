/** Turns an axios error into a message that is safe and friendly to show the user. */
export const getErrorMessage = (error, fallback = "Something went wrong. Please try again.") => {
    const data = error?.response?.data;

    if (data?.fieldErrors) {
        const first = Object.values(data.fieldErrors)[0];
        if (first) return first;
    }
    if (data?.message) return data.message;
    if (!error?.response) return "Cannot reach the server. Is the backend running?";
    return fallback;
};
